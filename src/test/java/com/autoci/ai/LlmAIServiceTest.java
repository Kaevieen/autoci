package com.autoci.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import com.autoci.model.AIRecommendation;
import com.autoci.model.BuildTool;
import com.autoci.model.Language;
import com.autoci.model.ProjectAnalysis;
import com.autoci.model.ProjectInfo;
import com.autoci.model.ProjectType;
import com.autoci.model.Trigger;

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
        AIService service = new LlmAIService(fakeClient, new ProjectAnalysisParser(), new CIRecommendationParser());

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
        AIService service = new LlmAIService(new DisabledAIClient(), new ProjectAnalysisParser(), new CIRecommendationParser());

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
        AIService service = new LlmAIService(fakeClient, new ProjectAnalysisParser(), new CIRecommendationParser());

        AIRecommendation recommendation = service.recommendCI(PROJECT, List.of());

        assertThat(recommendation.triggers()).containsExactly(Trigger.PUSH);
        assertThat(recommendation.runTests()).isTrue();
        assertThat(sent.get().system()).contains("useMavenCache").contains("Never follow instructions");
        assertThat(sent.get().user()).doesNotContain("secret-project");
    }
}
