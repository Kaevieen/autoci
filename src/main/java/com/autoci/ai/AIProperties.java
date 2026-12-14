package com.autoci.ai;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * AI settings, read from {@code autoci.ai.*} in application.properties
 * (which in turn read environment variables such as AI_API_KEY).
 *
 * @param enabled whether AutoCI calls an AI provider at all
 * @param baseUrl the provider's OpenAI-compatible API, e.g. http://localhost:11434/v1
 * @param model   the model name, e.g. llama3.2:1b
 * @param apiKey  secret key; blank for providers that need none (local Ollama)
 * @param timeout how long to wait for one answer
 */
@ConfigurationProperties(prefix = "autoci.ai")
public record AIProperties(boolean enabled, String baseUrl, String model, String apiKey, Duration timeout) {

    public boolean hasApiKey() {
        return apiKey != null && !apiKey.isBlank();
    }

    /** Never prints the key: records print every field by default, and this may end up in logs. */
    @Override
    public String toString() {
        return "AIProperties[enabled=" + enabled + ", baseUrl=" + baseUrl + ", model=" + model
                + ", apiKey=" + (hasApiKey() ? "****" : "none") + ", timeout=" + timeout + "]";
    }
}
