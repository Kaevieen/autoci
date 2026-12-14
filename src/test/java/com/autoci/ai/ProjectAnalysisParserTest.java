package com.autoci.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.autoci.model.ProjectAnalysis;
import com.autoci.model.ProjectType;

/** The AI's answer is untrusted input: these tests feed it good and bad answers. */
class ProjectAnalysisParserTest {

    private final ProjectAnalysisParser parser = new ProjectAnalysisParser();

    @Test
    void parsesAWellFormedAnswer() {
        ProjectAnalysis analysis = parser.parse("""
                {"summary": "A Spring Boot REST service.", "projectType": "WEB_SERVICE",
                 "observations": ["Has JUnit tests", "No Dockerfile"]}
                """);

        assertThat(analysis.summary()).isEqualTo("A Spring Boot REST service.");
        assertThat(analysis.projectType()).isEqualTo(ProjectType.WEB_SERVICE);
        assertThat(analysis.observations()).containsExactly("Has JUnit tests", "No Dockerfile");
    }

    @Test
    void projectTypeIsCaseInsensitive() {
        assertThat(parser.parse("{\"summary\": \"x\", \"projectType\": \" library \"}").projectType())
                .isEqualTo(ProjectType.LIBRARY);
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"MICROSERVICE\"", "null", "\"\""})
    void unknownProjectTypeFallsBackToOther(String type) {
        assertThat(parser.parse("{\"summary\": \"x\", \"projectType\": " + type + "}").projectType())
                .isEqualTo(ProjectType.OTHER);
    }

    @Test
    void extraFieldsAreIgnored() {
        assertThat(parser.parse("{\"summary\": \"x\", \"yaml\": \"on: push\"}").summary()).isEqualTo("x");
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"summary\": \"   \"}", "{\"summary\": null}"})
    void missingSummaryIsRejected(String json) {
        assertThatThrownBy(() -> parser.parse(json))
                .isInstanceOf(AIResponseException.class)
                .hasMessageContaining("no summary");
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"summary\": [\"a\"]}", "{\"summary\": \"x\", \"observations\": \"one\"}"})
    void wrongTypesAreRejected(String json) {
        assertThatThrownBy(() -> parser.parse(json))
                .isInstanceOf(AIResponseException.class)
                .hasMessageContaining("expected shape");
    }

    @Test
    void observationsAreCleanedAndLimited() {
        ProjectAnalysis analysis = parser.parse("""
                {"summary": "x", "observations": ["1", " ", null, "2", "3", "4", "5", "6"]}
                """);

        assertThat(analysis.observations()).containsExactly("1", "2", "3", "4", "5");
    }

    @Test
    void longTextIsShortened() {
        String longText = "a".repeat(2_000);

        ProjectAnalysis analysis = parser.parse(
                "{\"summary\": \"" + longText + "\", \"observations\": [\"" + longText + "\"]}");

        assertThat(analysis.summary()).hasSize(ProjectAnalysisParser.MAX_SUMMARY).endsWith("…");
        assertThat(analysis.observations().getFirst()).hasSize(ProjectAnalysisParser.MAX_OBSERVATION);
    }

    @Test
    void controlCharactersAreRemoved() {
        assertThat(parser.parse("{\"summary\": \"line one\\nline two\\u0007\"}").summary())
                .isEqualTo("line one line two");
    }
}
