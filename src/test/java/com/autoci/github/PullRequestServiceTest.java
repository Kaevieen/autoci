package com.autoci.github;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;

import com.autoci.validator.CIValidator;
import com.autoci.validator.SecretScanner;
import com.autoci.validator.StepCheck;
import com.autoci.validator.StructureCheck;

class PullRequestServiceTest {

    private static final GitHubRepository REPO = new GitHubRepository("octo", "app");
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-14T09:30:00Z"), ZoneOffset.UTC);

    private final GitHubClient github = mock(GitHubClient.class);
    private final CIValidator validator =
            new CIValidator(List.of(new StructureCheck(), new StepCheck()), new SecretScanner());
    private final PullRequestService service = new PullRequestService(github, validator, CLOCK);
    private String goodWorkflow;

    @BeforeEach
    void setUp() throws IOException {
        goodWorkflow = new ClassPathResource("expected/java-maven-full.yml").getContentAsString(StandardCharsets.UTF_8);
        when(github.hasToken()).thenReturn(true);
        when(github.defaultBranch(REPO)).thenReturn("main");
        when(github.branchHead(REPO, "main")).thenReturn("abc");
    }

    private static HttpStatus statusOf(Throwable e) {
        return ((GitHubException) e).status();
    }

    @Test
    void createsBranchThenFileThenPullRequest() {
        when(github.createPullRequest(eq(REPO), anyString(), eq("main"), anyString(), anyString()))
                .thenReturn("https://github.com/octo/app/pull/1");

        PullRequestResult result = service.propose(REPO, goodWorkflow);

        assertThat(result.url()).isEqualTo("https://github.com/octo/app/pull/1");
        assertThat(result.branch()).isEqualTo("autoci/ci-workflow-20261214-093000");
        InOrder order = inOrder(github);
        order.verify(github).createBranch(REPO, result.branch(), "abc");
        order.verify(github).createFile(eq(REPO), eq(result.branch()), eq(".github/workflows/ci.yml"),
                eq(goodWorkflow), anyString());
        order.verify(github).createPullRequest(eq(REPO), eq(result.branch()), eq("main"), anyString(), anyString());
    }

    @Test
    void invalidWorkflowIsNeverSent() {
        assertThatThrownBy(() -> service.propose(REPO, goodWorkflow.replace("'21'", "'999'")))
                .satisfies(e -> assertThat(statusOf(e)).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT));

        verify(github, never()).createBranch(any(), any(), any());
    }

    @Test
    void existingWorkflowIsNeverOverwritten() {
        when(github.fileContent(REPO, ".github/workflows/ci.yml", "abc")).thenReturn("name: theirs");

        assertThatThrownBy(() -> service.propose(REPO, goodWorkflow))
                .hasMessageContaining("never overwrites")
                .satisfies(e -> assertThat(statusOf(e)).isEqualTo(HttpStatus.CONFLICT));
        verify(github, never()).createBranch(any(), any(), any());
    }

    @Test
    void tokenIsRequired() {
        when(github.hasToken()).thenReturn(false);

        assertThatThrownBy(() -> service.propose(REPO, goodWorkflow)).hasMessageContaining("GITHUB_TOKEN");
        verify(github, never()).defaultBranch(any());
    }
}
