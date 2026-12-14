package com.autoci.ai;

/**
 * One question for the AI.
 *
 * @param system instructions: the AI's role and the exact JSON shape to answer in
 * @param user   the data to work on, e.g. a ProjectInfo as JSON
 */
public record AIPrompt(String system, String user) {

    public AIPrompt {
        if (system == null || system.isBlank() || user == null || user.isBlank()) {
            throw new IllegalArgumentException("Both system and user prompts are required");
        }
    }
}
