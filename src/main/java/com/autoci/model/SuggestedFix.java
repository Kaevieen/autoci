package com.autoci.model;

import java.util.List;

/**
 * One fix the AI suggests, for the user to review. AutoCI never applies it.
 *
 * @param warnings AutoCI's own warnings about this suggestion (e.g. "skips tests"), never from the AI
 */
public record SuggestedFix(String title, String details, List<String> warnings) {

    public SuggestedFix {
        warnings = warnings == null ? List.of() : List.copyOf(warnings);
    }

    public SuggestedFix withWarnings(List<String> newWarnings) {
        return new SuggestedFix(title, details, newWarnings);
    }
}
