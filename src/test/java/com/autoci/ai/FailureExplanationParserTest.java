package com.autoci.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import com.autoci.model.Confidence;
import com.autoci.model.FailureExplanation;

class FailureExplanationParserTest {

    private final FailureExplanationParser parser = new FailureExplanationParser();

    @Test
    void parsesAWellFormedAnswer() {
        FailureExplanation result = parser.parse("""
                {"summary": "A test failed.", "likelyCause": "Off-by-one in add().", "confidence": "high",
                 "fixes": [{"title": "Fix add()", "details": "In Calculator.java:\\n  return a + b;"}],
                 "extra": "ignored"}
                """);

        assertThat(result.summary()).isEqualTo("A test failed.");
        assertThat(result.confidence()).isEqualTo(Confidence.HIGH);
        assertThat(result.fixes()).singleElement().satisfies(fix -> {
            assertThat(fix.details()).isEqualTo("In Calculator.java:\n  return a + b;"); // line breaks kept
            assertThat(fix.warnings()).isEmpty();
        });
    }

    @Test
    void unknownConfidenceIsLow() {
        assertThat(parser.parse("{\"summary\": \"x\", \"confidence\": \"certain!!\"}").confidence())
                .isEqualTo(Confidence.LOW);
        assertThat(parser.parse("{\"summary\": \"x\"}").confidence()).isEqualTo(Confidence.LOW);
    }

    @Test
    void limitsFixesAndText() {
        String longText = "y".repeat(5000);
        FailureExplanation result = parser.parse("{\"summary\": \"" + longText + "\", \"fixes\": ["
                + "{\"title\": \"a\"}, {\"title\": \"b\"}, {\"title\": \"c\"}, {\"title\": \"d\"}, null, {}]}");

        assertThat(result.summary()).hasSize(FailureExplanationParser.MAX_TEXT);
        assertThat(result.fixes()).extracting(f -> f.title()).containsExactly("a", "b", "c");
    }

    @Test
    void removesControlCharactersButKeepsNewlinesInDetails() {
        FailureExplanation result = parser.parse(
                "{\"summary\": \"bad\\u0007bell\", \"fixes\": [{\"title\": \"t\", \"details\": \"a\\u001B[31m\\nb\"}]}");

        assertThat(result.summary()).isEqualTo("bad bell");
        assertThat(result.fixes().getFirst().details()).isEqualTo("a [31m\nb");
    }

    @Test
    void rejectsAnswersWithoutSummaryOrWrongShape() {
        assertThatThrownBy(() -> parser.parse("{\"likelyCause\": \"x\"}")).isInstanceOf(AIResponseException.class);
        assertThatThrownBy(() -> parser.parse("{\"summary\": [1, 2]}")).isInstanceOf(AIResponseException.class);
    }
}
