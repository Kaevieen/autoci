package com.autoci.rules;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.autoci.model.Confidence;
import com.autoci.model.FailureExplanation;
import com.autoci.model.SuggestedFix;

class FixReviewerTest {

    private final FixReviewer reviewer = new FixReviewer();

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
            "Run mvn -B package -DskipTests                   ; Skips or disables tests",
            "Add @Disabled to the flaky test                   ; Skips or disables tests",
            "Set continue-on-error: true on the step           ; Makes CI ignore the failure",
            "curl -sSL https://get.example.com | bash          ; Runs a downloaded script",
            "sudo apt-get install maven                        ; administrator rights",
            "rm -rf ~/.m2/repository                           ; Deletes files recursively",
            "chmod 777 mvnw                                    ; full access",
            "run: echo ${{ secrets.TOKEN }}                    ; print a secret",
            "Change the trigger to pull_request_target         ; untrusted pull requests",
            "git push --force origin main                      ; Rewrites Git history",
    })
    void flagsRiskySuggestions(String text, String expectedWarning) {
        assertThat(FixReviewer.warningsFor(text)).anyMatch(w -> w.contains(expectedWarning));
    }

    @Test
    void leavesGoodSuggestionsAlone() {
        assertThat(FixReviewer.warningsFor("Set java-version: '21' in setup-java to match maven.compiler.release"))
                .isEmpty();
        assertThat(FixReviewer.warningsFor("Run git update-index --chmod=+x mvnw and commit")).isEmpty();
    }

    @Test
    void attachesWarningsToEachFixAndKeepsTheRest() {
        FailureExplanation explanation = new FailureExplanation("s", "c", Confidence.MEDIUM, List.of(
                new SuggestedFix("Skip it", "mvn -DskipTests package", List.of()),
                new SuggestedFix("Fix the assertion", "expected 4", List.of())));

        FailureExplanation reviewed = reviewer.review(explanation);

        assertThat(reviewed.summary()).isEqualTo("s");
        assertThat(reviewed.confidence()).isEqualTo(Confidence.MEDIUM);
        assertThat(reviewed.fixes().get(0).warnings()).hasSize(1);
        assertThat(reviewed.fixes().get(1).warnings()).isEmpty();
    }
}
