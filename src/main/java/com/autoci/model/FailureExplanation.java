package com.autoci.model;

import java.util.List;

/** The AI's explanation of a CI failure, validated and reviewed by AutoCI. Advice only. */
public record FailureExplanation(String summary, String likelyCause, Confidence confidence,
        List<SuggestedFix> fixes) {

    public FailureExplanation {
        fixes = fixes == null ? List.of() : List.copyOf(fixes);
    }
}
