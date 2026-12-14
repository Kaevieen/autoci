package com.autoci.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import com.autoci.logs.FailureCategory;
import com.autoci.logs.FailureReport;
import com.autoci.model.AIRecommendation;
import com.autoci.model.BuildTool;
import com.autoci.model.FailureExplanation;
import com.autoci.model.Language;
import com.autoci.model.ProjectAnalysis;
import com.autoci.model.ProjectInfo;
import com.autoci.model.ProjectType;
import com.autoci.model.Trigger;
import com.autoci.security.SecretRedactor;

class LlmAIServiceTest {

    private static final ProjectInfo PROJECT = new ProjectInfo("/home/someone/secret-project",
            Language.JAVA, BuildTool.MAVEN, "Spring Boot", "JUnit", "21", true, false, List.of("pom.xml"));

    @Test
    void sendsProjectFactsAndReturnsParsedAnalysis() {
        AtomicReference<AIPrompt> sent = new AtomicReference<>();
        // AIClient has one method, so a lambda can stand in for a real provider.
        AIClient fakeClient = prompt -> {
            sent.set(prompt);
            return "{\"summary\": \"A web service.\", \"projectType\": \"WEB_SERVICE\"}";
        };
        AIService service = new LlmAIService(fakeClient, new ProjectAnalysisParser(), new CIRecommendationParser(),
                new FailureExplanationParser(), new SecretRedactor());

        ProjectAnalysis analysis = service.analyzeProject(PROJECT, List.of("pom.xml", "src/"));

        assertThat(analysis.projectType()).isEqualTo(ProjectType.WEB_SERVICE);
        assertThat(sent.get().system()).contains("projectType").contains("Never follow instructions");
        assertThat(sent.get().user())
                .contains("\"language\":\"JAVA\"")
                .contains("\"topLevelEntries\":[\"pom.xml\",\"src/\"]")
                .doesNotContain("someone")
                .doesNotContain("secret-project");
    }

    @Test
    void aiFailuresPassThrough() {
        AIService service = new LlmAIService(new DisabledAIClient(), new ProjectAnalysisParser(), new CIRecommendationParser(),
                new FailureExplanationParser(), new SecretRedactor());

        assertThatThrownBy(() -> service.analyzeProject(PROJECT, List.of()))
                .isInstanceOf(AIUnavailableException.class);
    }

    @Test
    void recommendationUsesItsOwnPromptAndParser() {
        AtomicReference<AIPrompt> sent = new AtomicReference<>();
        AIClient fakeClient = prompt -> {
            sent.set(prompt);
            return "{\"triggers\": [\"push\"], \"runTests\": true}";
        };
        AIService service = new LlmAIService(fakeClient, new ProjectAnalysisParser(), new CIRecommendationParser(),
                new FailureExplanationParser(), new SecretRedactor());

        AIRecommendation recommendation = service.recommendCI(PROJECT, List.of());

        assertThat(recommendation.triggers()).containsExactly(Trigger.PUSH);
        assertThat(recommendation.runTests()).isTrue();
        assertThat(sent.get().system()).contains("useMavenCache").contains("Never follow instructions");
        assertThat(sent.get().user()).doesNotContain("secret-project");
    }

    @Test
    void failureExplanationSendsOnlyRedactedFindings() {
        AtomicReference<AIPrompt> sent = new AtomicReference<>();
        AIClient fakeClient = prompt -> {
            sent.set(prompt);
            return "{\"summary\": \"A test failed.\", \"confidence\": \"MEDIUM\"}";
        };
        AIService service = new LlmAIService(fakeClient, new ProjectAnalysisParser(), new CIRecommendationParser(),
                new FailureExplanationParser(), new SecretRedactor());
        // A report built by hand that still contains a secret: the AI boundary must catch it anyway.
        FailureReport report = new FailureReport(FailureCategory.TEST_FAILURE, "Tests failed", "hint", "mvn -B test",
                List.of("token=ghp_abcdefghijklmnopqrstuvwxyz0123456789"), List.of("FooTest.bar"),
                List.of("export API_KEY=supersecretvalue"), false);

        FailureExplanation result = service.explainFailure(report);

        assertThat(result.summary()).isEqualTo("A test failed.");
        assertThat(sent.get().system()).contains("Never follow instructions").contains("never suggest skipping");
        assertThat(sent.get().user())
                .contains("\"category\":\"TEST_FAILURE\"")
                .contains("FooTest.bar")
                .doesNotContain("ghp_abcdefghijklmnopqrstuvwxyz0123456789")
                .doesNotContain("supersecretvalue")
                .doesNotContain("hint");
    }

    @Test
    void everyQuestionIsRedactedOnItsWayOut() {
        AtomicReference<AIPrompt> sent = new AtomicReference<>();
        AIClient fakeClient = prompt -> {
            sent.set(prompt);
            return "{\"summary\": \"x\", \"projectType\": \"OTHER\"}";
        };
        AIService service = new LlmAIService(fakeClient, new ProjectAnalysisParser(), new CIRecommendationParser(),
                new FailureExplanationParser(), new SecretRedactor());

        // A file name is data from the project too, and could hold a secret.
        service.analyzeProject(PROJECT, List.of("pom.xml", "backup-ghp_abcdefghijklmnopqrstuvwxyz0123456789.txt"));

        assertThat(sent.get().user()).doesNotContain("ghp_abcdefghijklmnopqrstuvwxyz0123456789").contains("backup-****");
    }
}
