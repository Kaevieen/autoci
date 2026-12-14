package com.autoci.logs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.autoci.github.GitHubClient;
import com.autoci.github.GitHubException;
import com.autoci.github.GitHubRepository;
import com.autoci.security.SecretRedactor;

class FailureAnalysisServiceTest {

    private static final GitHubRepository REPO = new GitHubRepository("octo", "app");

    private final GitHubClient github = mock(GitHubClient.class);
    private final FailureAnalysisService service =
            new FailureAnalysisService(new FailureLogParser(new SecretRedactor()), github);

    @Test
    void needsATokenForGitHubLogs() {
        when(github.hasToken()).thenReturn(false);

        assertThatThrownBy(() -> service.analyzeJob(REPO, 7))
                .isInstanceOfSatisfying(GitHubException.class,
                        e -> assertThat(e.status()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE))
                .hasMessageContaining("GITHUB_TOKEN");
        verify(github, never()).jobLog(any(), anyLong());
    }

    @Test
    void parsesTheJobLogAndKeepsTheTruncatedFlag() {
        when(github.hasToken()).thenReturn(true);
        when(github.jobLog(REPO, 7)).thenReturn(new GitHubClient.LogText("[ERROR] cannot find symbol\n", true));

        FailureReport report = service.analyzeJob(REPO, 7);

        assertThat(report.category()).isEqualTo(FailureCategory.COMPILATION_ERROR);
        assertThat(report.truncated()).isTrue();
    }
}
