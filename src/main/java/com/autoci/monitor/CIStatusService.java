package com.autoci.monitor;

import java.util.List;

import org.springframework.stereotype.Service;

import com.autoci.github.GitHubClient;
import com.autoci.github.GitHubRepository;

/** Reads CI results from GitHub Actions. Read-only: it never re-runs or changes anything. */
@Service
public class CIStatusService {

    static final int RECENT_RUNS = 10;
    private static final int SHORT_SHA = 7;

    private final GitHubClient github;

    public CIStatusService(GitHubClient github) {
        this.github = github;
    }

    public CIStatus status(GitHubRepository repo) {
        List<CIRun> runs = github.workflowRuns(repo, RECENT_RUNS).stream().map(CIStatusService::toRun).toList();
        String latest = runs.isEmpty() ? CIStatus.NONE : runs.getFirst().state().name();
        return new CIStatus(repo.toString(), latest, runs);
    }

    public List<CIJob> jobs(GitHubRepository repo, long runId) {
        return github.runJobs(repo, runId).stream().map(CIStatusService::toJob).toList();
    }

    private static CIRun toRun(GitHubClient.WorkflowRun run) {
        return new CIRun(run.id(), run.name(), run.title(), run.branch(), shortSha(run.commit()), run.event(),
                CIState.of(run.status(), run.conclusion()), httpsOnly(run.url()), run.createdAt());
    }

    private static CIJob toJob(GitHubClient.Job job) {
        List<String> failedSteps = job.steps() == null ? List.of() : job.steps().stream()
                .filter(step -> CIState.of(step.status(), step.conclusion()) == CIState.FAILURE)
                .map(GitHubClient.JobStep::name)
                .toList();
        return new CIJob(job.id(), job.name(), CIState.of(job.status(), job.conclusion()),
                httpsOnly(job.url()), failedSteps);
    }

    private static String shortSha(String sha) {
        return sha == null || sha.length() <= SHORT_SHA ? sha : sha.substring(0, SHORT_SHA);
    }

    /** Links come from GitHub, but are still never passed on unless they are plain https. */
    private static String httpsOnly(String url) {
        return url != null && url.startsWith("https://") ? url : null;
    }
}
