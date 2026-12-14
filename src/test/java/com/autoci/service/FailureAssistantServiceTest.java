package com.autoci.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import com.autoci.ai.AIService;
import com.autoci.github.GitHubClient;
import com.autoci.logs.FailureAnalysisService;
import com.autoci.logs.FailureCategory;
import com.autoci.logs.FailureLogParser;
import com.autoci.model.Confidence;
import com.autoci.model.FailureExplanation;
import com.autoci.model.SuggestedFix;
import com.autoci.rules.FixReviewer;
import com.autoci.security.SecretRedactor;

class FailureAssistantServiceTest {

    private final AIService ai = mock(AIService.class);
    private final FailureAssistantService service = new FailureAssistantService(
            new FailureAnalysisService(new FailureLogParser(new SecretRedactor()), mock(GitHubClient.class)),
            ai, new FixReviewer());

    @Test
    void explainsAFailureAndReviewsTheFixes() {
        when(ai.explainFailure(any())).thenReturn(new FailureExplanation("Tests fail.", "Bug.", Confidence.HIGH,
                List.of(new SuggestedFix("Ignore failures", "-Dmaven.test.failure.ignore=true", List.of()))));

        FailureAssistance result = service.explainLog("[ERROR] There are test failures.\n");

        assertThat(result.report().category()).isEqualTo(FailureCategory.TEST_FAILURE);
        assertThat(result.explanation().fixes().getFirst().warnings())
                .containsExactly("Skips or disables tests: this hides the failure instead of fixing it");
    }

    @Test
    void doesNotAskTheAIWhenThereIsNoFailure() {
        assertThatThrownBy(() -> service.explainLog("[INFO] BUILD SUCCESS\n"))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("No failure found");
        verify(ai, never()).explainFailure(any());
    }
}
