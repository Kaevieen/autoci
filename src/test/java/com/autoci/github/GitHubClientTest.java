package com.autoci.github;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.headerDoesNotExist;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** Uses a fake GitHub server: nothing here touches the real GitHub. */
class GitHubClientTest {

    private static final String API = "https://api.github.com";
    private static final GitHubRepository REPO = new GitHubRepository("octo", "app");

    private MockRestServiceServer server;

    private GitHubClient client(String token) {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        return new GitHubClient(new GitHubProperties(API, token), builder);
    }

    @Test
    void readsDefaultBranchWithToken() {
        GitHubClient github = client("test-token");
        server.expect(requestTo(API + "/repos/octo/app"))
                .andExpect(header("Authorization", "Bearer test-token"))
                .andExpect(header("X-GitHub-Api-Version", "2022-11-28"))
                .andRespond(withSuccess("{\"default_branch\": \"main\", \"id\": 1}", MediaType.APPLICATION_JSON));

        assertThat(github.defaultBranch(REPO)).isEqualTo("main");
        server.verify();
    }

    @Test
    void worksAnonymouslyWithoutToken() {
        GitHubClient github = client("");
        server.expect(requestTo(API + "/repos/octo/app"))
                .andExpect(headerDoesNotExist("Authorization"))
                .andRespond(withSuccess("{\"default_branch\": \"main\"}", MediaType.APPLICATION_JSON));

        assertThat(github.defaultBranch(REPO)).isEqualTo("main");
    }

    @Test
    void readsTheTreeOfNames() {
        GitHubClient github = client("");
        server.expect(requestTo(API + "/repos/octo/app/git/trees/abc123?recursive=1"))
                .andRespond(withSuccess("""
                        {"sha": "abc123", "truncated": false, "tree": [
                          {"path": "pom.xml", "type": "blob", "size": 10},
                          {"path": "src", "type": "tree"}]}
                        """, MediaType.APPLICATION_JSON));

        GitHubClient.Tree tree = github.tree(REPO, "abc123");

        assertThat(tree.truncated()).isFalse();
        assertThat(tree.tree()).extracting(GitHubClient.TreeEntry::path).containsExactly("pom.xml", "src");
        assertThat(tree.tree().get(1).isFolder()).isTrue();
    }

    @Test
    void missingFileGivesNull() {
        GitHubClient github = client("");
        server.expect(requestTo(API + "/repos/octo/app/contents/.github/workflows/ci.yml?ref=abc"))
                .andRespond(withResourceNotFound());

        assertThat(github.fileContent(REPO, ".github/workflows/ci.yml", "abc")).isNull();
    }

    @Test
    void createsPullRequestAndReturnsItsUrl() {
        GitHubClient github = client("t");
        server.expect(requestTo(API + "/repos/octo/app/pulls"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.head").value("autoci/x"))
                .andExpect(jsonPath("$.base").value("main"))
                .andRespond(withSuccess("{\"html_url\": \"https://github.com/octo/app/pull/7\"}",
                        MediaType.APPLICATION_JSON));

        assertThat(github.createPullRequest(REPO, "autoci/x", "main", "Title", "Body"))
                .isEqualTo("https://github.com/octo/app/pull/7");
    }

    @Test
    void createFileSendsBase64Content() {
        GitHubClient github = client("t");
        server.expect(requestTo(API + "/repos/octo/app/contents/.github/workflows/ci.yml"))
                .andExpect(method(HttpMethod.PUT))
                .andExpect(jsonPath("$.content").value("bmFtZTogQ0kK")) // "name: CI\n"
                .andExpect(jsonPath("$.branch").value("autoci/x"))
                .andRespond(withSuccess());

        github.createFile(REPO, "autoci/x", ".github/workflows/ci.yml", "name: CI\n", "msg");
        server.verify();
    }

    @Test
    void errorsBecomeClearMessages() {
        GitHubClient github = client("t");
        server.expect(requestTo(API + "/repos/octo/app")).andRespond(withResourceNotFound());

        assertThatThrownBy(() -> github.defaultBranch(REPO))
                .isInstanceOf(GitHubException.class)
                .hasMessageContaining("not found")
                .extracting(e -> ((GitHubException) e).status()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void badTokenIsReported() {
        GitHubClient github = client("t");
        server.expect(requestTo(API + "/repos/octo/app")).andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertThatThrownBy(() -> github.defaultBranch(REPO)).hasMessageContaining("GITHUB_TOKEN");
    }

    @Test
    void refusesToSendTokenOverPlainHttp() {
        assertThatThrownBy(() -> new GitHubClient(new GitHubProperties("http://git.example.com", "t"),
                RestClient.builder()))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void propertiesNeverPrintTheToken() {
        assertThat(new GitHubProperties(API, "ghp_secret").toString()).doesNotContain("ghp_secret");
    }

    @Test
    void readsRecentWorkflowRuns() {
        GitHubClient github = client("");
        server.expect(requestTo(API + "/repos/octo/app/actions/runs?per_page=10"))
                .andRespond(withSuccess("""
                        {"total_count": 1, "workflow_runs": [{"id": 42, "name": "Java CI",
                          "display_title": "Add tests", "head_branch": "main", "head_sha": "abc",
                          "event": "push", "status": "completed", "conclusion": "failure",
                          "html_url": "https://github.com/octo/app/actions/runs/42",
                          "created_at": "2026-12-14T09:00:00Z", "run_attempt": 1}]}
                        """, MediaType.APPLICATION_JSON));

        List<GitHubClient.WorkflowRun> runs = github.workflowRuns(REPO, 10);

        assertThat(runs).singleElement().satisfies(run -> {
            assertThat(run.id()).isEqualTo(42);
            assertThat(run.title()).isEqualTo("Add tests");
            assertThat(run.conclusion()).isEqualTo("failure");
        });
    }

    @Test
    void readsJobsOfARun() {
        GitHubClient github = client("");
        server.expect(requestTo(API + "/repos/octo/app/actions/runs/42/jobs"))
                .andRespond(withSuccess("""
                        {"total_count": 1, "jobs": [{"id": 7, "name": "build", "status": "completed",
                          "conclusion": "failure", "html_url": "https://github.com/octo/app/actions/runs/42/job/7",
                          "steps": [{"name": "Run tests", "status": "completed", "conclusion": "failure", "number": 3}]}]}
                        """, MediaType.APPLICATION_JSON));

        List<GitHubClient.Job> jobs = github.runJobs(REPO, 42);

        assertThat(jobs).singleElement().satisfies(job -> {
            assertThat(job.name()).isEqualTo("build");
            assertThat(job.steps()).extracting(GitHubClient.JobStep::name).containsExactly("Run tests");
        });
    }

    @Test
    void downloadsJobLogWithoutSendingTheTokenToTheDownloadHost() {
        GitHubClient github = client("test-token");
        String signed = "https://results-receiver.actions.githubusercontent.com/log?sig=abc%2Bdef";
        server.expect(requestTo(API + "/repos/octo/app/actions/jobs/7/logs"))
                .andExpect(header("Authorization", "Bearer test-token"))
                .andRespond(withStatus(HttpStatus.FOUND).location(java.net.URI.create(signed)));
        server.expect(requestTo(signed))
                .andExpect(headerDoesNotExist("Authorization"))
                .andRespond(withSuccess("line 1\n[ERROR] boom\n", MediaType.TEXT_PLAIN));

        GitHubClient.LogText log = github.jobLog(REPO, 7);

        assertThat(log.text()).isEqualTo("line 1\n[ERROR] boom\n");
        assertThat(log.truncated()).isFalse();
        server.verify();
    }

    @Test
    void refusesANonHttpsLogLocation() {
        GitHubClient github = client("test-token");
        server.expect(requestTo(API + "/repos/octo/app/actions/jobs/7/logs"))
                .andRespond(withStatus(HttpStatus.FOUND).location(java.net.URI.create("http://evil.example.com/log")));

        assertThatThrownBy(() -> github.jobLog(REPO, 7)).isInstanceOf(GitHubException.class)
                .hasMessageContaining("unexpected log location");
    }

    @Test
    void jobLogErrorsAreTranslated() {
        GitHubClient github = client("test-token");
        server.expect(requestTo(API + "/repos/octo/app/actions/jobs/7/logs"))
                .andRespond(withStatus(HttpStatus.FORBIDDEN));

        assertThatThrownBy(() -> github.jobLog(REPO, 7)).isInstanceOf(GitHubException.class)
                .hasMessageContaining("Actions (read)");
    }

    @Test
    void readTailKeepsOnlyTheEndFromALineStart() {
        String log = "first line\nsecond line\nthird line\n";

        GitHubClient.LogText tail = GitHubClient.readTail(
                new java.io.ByteArrayInputStream(log.getBytes(java.nio.charset.StandardCharsets.UTF_8)), 15);

        assertThat(tail.truncated()).isTrue();
        assertThat(tail.text()).isEqualTo("third line\n");
    }
}
