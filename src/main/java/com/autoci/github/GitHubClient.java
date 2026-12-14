package com.autoci.github;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/** The GitHub REST API calls AutoCI needs, and nothing more. */
@Component
public class GitHubClient {

    private static final Logger log = LoggerFactory.getLogger(GitHubClient.class);

    static final int MAX_FILE_BYTES = 1_000_000;

    /** File paths are AutoCI's own constants (pom.xml, .github/workflows/ci.yml), never user input. */
    private static final Pattern SAFE_FILE_PATH = Pattern.compile("[A-Za-z0-9._-]+(/[A-Za-z0-9._-]+)*");

    // --- The JSON shapes GitHub returns (only the fields we use) ---

    @JsonIgnoreProperties(ignoreUnknown = true)
    record RepoResponse(@JsonProperty("default_branch") String defaultBranch) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record RefResponse(GitObject object) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record GitObject(String sha) {
    }

    /** One file ("blob") or folder ("tree") in the repository. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record TreeEntry(String path, String type) {

        public boolean isFolder() {
            return "tree".equals(type);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Tree(List<TreeEntry> tree, boolean truncated) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record PullResponse(@JsonProperty("html_url") String htmlUrl) {
    }

    /** One GitHub Actions run, as the runs API returns it. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record WorkflowRun(long id, String name, @JsonProperty("display_title") String title,
            @JsonProperty("head_branch") String branch, @JsonProperty("head_sha") String commit,
            String event, String status, String conclusion,
            @JsonProperty("html_url") String url, @JsonProperty("created_at") String createdAt) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record RunsResponse(@JsonProperty("workflow_runs") List<WorkflowRun> runs) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record JobStep(String name, String status, String conclusion) {
    }

    /** One job of a run, with its steps. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Job(long id, String name, String status, String conclusion,
            @JsonProperty("html_url") String url, List<JobStep> steps) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record JobsResponse(List<Job> jobs) {
    }

    private final RestClient restClient;
    private final boolean hasToken;

    @Autowired
    public GitHubClient(GitHubProperties properties) {
        this(properties, RestClient.builder());
    }

    /** For tests: lets them pass a builder connected to a fake server. */
    GitHubClient(GitHubProperties properties, RestClient.Builder builder) {
        requireSafeTokenTransport(properties);
        this.hasToken = properties.hasToken();
        builder.baseUrl(properties.apiUrl())
                .defaultHeader(HttpHeaders.ACCEPT, "application/vnd.github+json")
                .defaultHeader("X-GitHub-Api-Version", "2022-11-28");
        if (hasToken) {
            builder.defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + properties.token());
        }
        this.restClient = builder.build();
        log.info("GitHub: {}", properties);
    }

    public boolean hasToken() {
        return hasToken;
    }

    public String defaultBranch(GitHubRepository repo) {
        return call(repo, () -> restClient.get().uri("/repos/{o}/{n}", repo.owner(), repo.name())
                .retrieve().body(RepoResponse.class)).defaultBranch();
    }

    /** The commit a branch currently points to. */
    public String branchHead(GitHubRepository repo, String branch) {
        return call(repo, () -> restClient.get().uri("/repos/{o}/{n}/git/ref/heads/{b}", repo.owner(), repo.name(), branch)
                .retrieve().body(RefResponse.class)).object().sha();
    }

    /** Every file and folder name at a commit; names only, no contents. */
    public Tree tree(GitHubRepository repo, String commitSha) {
        return call(repo, () -> restClient.get()
                .uri("/repos/{o}/{n}/git/trees/{sha}?recursive=1", repo.owner(), repo.name(), commitSha)
                .retrieve().body(Tree.class));
    }

    /** A file's text, or null if it does not exist. Files over 1 MB are refused. */
    public String fileContent(GitHubRepository repo, String path, String ref) {
        try {
            byte[] bytes = restClient.get()
                    .uri(contentsUri(path) + "?ref={ref}", repo.owner(), repo.name(), ref)
                    .accept(MediaType.parseMediaType("application/vnd.github.raw+json"))
                    .retrieve().body(byte[].class);
            if (bytes != null && bytes.length > MAX_FILE_BYTES) {
                throw new GitHubException(HttpStatus.BAD_GATEWAY, path + " is larger than 1 MB");
            }
            return bytes == null ? "" : new String(bytes, StandardCharsets.UTF_8);
        } catch (HttpClientErrorException.NotFound e) {
            return null;
        } catch (RestClientException e) {
            throw translate(repo, e);
        }
    }

    public void createBranch(GitHubRepository repo, String branch, String fromSha) {
        call(repo, () -> restClient.post().uri("/repos/{o}/{n}/git/refs", repo.owner(), repo.name())
                .body(Map.of("ref", "refs/heads/" + branch, "sha", fromSha))
                .retrieve().toBodilessEntity());
    }

    /** Adds a NEW file on a branch (GitHub refuses if it already exists, since no sha is given). */
    public void createFile(GitHubRepository repo, String branch, String path, String content, String message) {
        String base64 = Base64.getEncoder().encodeToString(content.getBytes(StandardCharsets.UTF_8));
        call(repo, () -> restClient.put().uri(contentsUri(path), repo.owner(), repo.name())
                .body(Map.of("message", message, "content", base64, "branch", branch))
                .retrieve().toBodilessEntity());
    }

    /** Opens a pull request and returns its web address. */
    public String createPullRequest(GitHubRepository repo, String head, String base, String title, String body) {
        return call(repo, () -> restClient.post().uri("/repos/{o}/{n}/pulls", repo.owner(), repo.name())
                .body(Map.of("title", title, "head", head, "base", base, "body", body))
                .retrieve().body(PullResponse.class)).htmlUrl();
    }

    /** The most recent GitHub Actions runs, newest first. Read-only. */
    public List<WorkflowRun> workflowRuns(GitHubRepository repo, int count) {
        RunsResponse response = call(repo, () -> restClient.get()
                .uri("/repos/{o}/{n}/actions/runs?per_page={c}", repo.owner(), repo.name(), count)
                .retrieve().body(RunsResponse.class));
        return response.runs() == null ? List.of() : response.runs();
    }

    /** The jobs (and their steps) of one run. Read-only. */
    public List<Job> runJobs(GitHubRepository repo, long runId) {
        JobsResponse response = call(repo, () -> restClient.get()
                .uri("/repos/{o}/{n}/actions/runs/{id}/jobs", repo.owner(), repo.name(), runId)
                .retrieve().body(JobsResponse.class));
        return response.jobs() == null ? List.of() : response.jobs();
    }

    /**
     * The path goes into the URL as-is: passed as a {variable}, its "/" would be
     * encoded as %2F and GitHub would look for the wrong file.
     */
    private static String contentsUri(String path) {
        if (!SAFE_FILE_PATH.matcher(path).matches() || path.contains("..")) {
            throw new IllegalArgumentException("Unsafe file path: " + path);
        }
        return "/repos/{o}/{n}/contents/" + path;
    }

    private interface Call<T> {
        T run();
    }

    private <T> T call(GitHubRepository repo, Call<T> call) {
        try {
            T result = call.run();
            if (result == null) {
                throw new GitHubException(HttpStatus.BAD_GATEWAY, "GitHub returned an empty response");
            }
            return result;
        } catch (RestClientException e) {
            throw translate(repo, e);
        }
    }

    /** Turns GitHub's errors into messages a user can act on. The response body is never included. */
    private GitHubException translate(GitHubRepository repo, RestClientException e) {
        if (!(e instanceof RestClientResponseException response)) {
            return new GitHubException(HttpStatus.BAD_GATEWAY, "Could not reach GitHub", e);
        }
        return switch (response.getStatusCode().value()) {
            case 401 -> new GitHubException(HttpStatus.BAD_GATEWAY,
                    "GitHub rejected the token: check GITHUB_TOKEN", e);
            case 403 -> new GitHubException(HttpStatus.BAD_GATEWAY, hasToken
                    ? "The token is not allowed to do this: it needs Contents, Pull requests and Workflows (read and write)"
                    : "GitHub refused the request: set GITHUB_TOKEN (anonymous access is rate-limited)", e);
            case 404 -> new GitHubException(HttpStatus.NOT_FOUND, hasToken
                    ? "Repository " + repo + " not found, or the token cannot see it"
                    : "Repository " + repo + " not found (private repositories need GITHUB_TOKEN)", e);
            case 409, 422 -> new GitHubException(HttpStatus.CONFLICT,
                    "GitHub refused the change (HTTP " + response.getStatusCode().value() + ")", e);
            default -> new GitHubException(HttpStatus.BAD_GATEWAY,
                    "GitHub error (HTTP " + response.getStatusCode().value() + ")", e);
        };
    }

    /** A token sent over plain http to another machine could be read by anyone on the network. */
    private static void requireSafeTokenTransport(GitHubProperties properties) {
        URI uri = URI.create(properties.apiUrl());
        boolean local = "localhost".equals(uri.getHost()) || "127.0.0.1".equals(uri.getHost());
        if (properties.hasToken() && !"https".equals(uri.getScheme()) && !local) {
            throw new IllegalStateException("Refusing to send the GitHub token over plain http; use https");
        }
    }
}
