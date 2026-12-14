package com.autoci.monitor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.autoci.github.GitHubClient;
import com.autoci.github.GitHubClient.Job;
import com.autoci.github.GitHubClient.JobStep;
import com.autoci.github.GitHubClient.WorkflowRun;
import com.autoci.github.GitHubRepository;

class CIStatusServiceTest {

    private static final GitHubRepository REPO = new GitHubRepository("octo", "app");

    private final GitHubClient github = mock(GitHubClient.class);
    private final CIStatusService service = new CIStatusService(github);

    private static WorkflowRun run(long id, String status, String conclusion, String url) {
        return new WorkflowRun(id, "Java CI", "Fix build", "main",
                "0123456789abcdef", "push", status, conclusion, url, "2026-12-14T09:00:00Z");
    }

    @Test
    void latestIsTheNewestRun() {
        when(github.workflowRuns(REPO, CIStatusService.RECENT_RUNS)).thenReturn(List.of(
                run(2, "completed", "failure", "https://github.com/octo/app/actions/runs/2"),
                run(1, "completed", "success", "https://github.com/octo/app/actions/runs/1")));

        CIStatus status = service.status(REPO);

        assertThat(status.repository()).isEqualTo("octo/app");
        assertThat(status.latest()).isEqualTo("FAILURE");
        assertThat(status.runs()).extracting(CIRun::state).containsExactly(CIState.FAILURE, CIState.SUCCESS);
        assertThat(status.runs().getFirst().commit()).isEqualTo("0123456");
    }

    @Test
    void repositoryWithoutRunsReportsNone() {
        when(github.workflowRuns(REPO, CIStatusService.RECENT_RUNS)).thenReturn(List.of());

        assertThat(service.status(REPO).latest()).isEqualTo("NONE");
    }

    @Test
    void nonHttpsLinksAreDropped() {
        when(github.workflowRuns(REPO, CIStatusService.RECENT_RUNS))
                .thenReturn(List.of(run(1, "in_progress", null, "javascript:alert(1)")));

        CIRun only = service.status(REPO).runs().getFirst();

        assertThat(only.url()).isNull();
        assertThat(only.state()).isEqualTo(CIState.RUNNING);
    }

    @Test
    void jobsListTheirFailedSteps() {
        when(github.runJobs(REPO, 7)).thenReturn(List.of(
                new Job(1, "build", "completed", "failure", "https://github.com/octo/app/actions/runs/7/job/1", List.of(
                        new JobStep("Set up JDK", "completed", "success"),
                        new JobStep("Run tests", "completed", "failure"),
                        new JobStep("Build", "completed", "skipped"))),
                new Job(2, "lint", "in_progress", null, null, null)));

        List<CIJob> jobs = service.jobs(REPO, 7);

        assertThat(jobs.get(0).state()).isEqualTo(CIState.FAILURE);
        assertThat(jobs.get(0).failedSteps()).containsExactly("Run tests");
        assertThat(jobs.get(1).state()).isEqualTo(CIState.RUNNING);
        assertThat(jobs.get(1).failedSteps()).isEmpty();
    }
}
