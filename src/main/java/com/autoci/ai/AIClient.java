package com.autoci.ai;

/**
 * Sends a prompt to an AI provider and returns its answer as JSON text.
 *
 * <p>The rest of AutoCI depends only on this interface, never on a provider,
 * so switching providers is a configuration change. The returned JSON is
 * syntactically valid but not yet trusted: callers must check its contents.
 */
public interface AIClient {

    /**
     * @return a JSON object as text
     * @throws AIUnavailableException if AI is off or the provider can't be reached
     * @throws AIResponseException    if the provider answers with something that isn't a JSON object
     */
    String completeJson(AIPrompt prompt);
}
