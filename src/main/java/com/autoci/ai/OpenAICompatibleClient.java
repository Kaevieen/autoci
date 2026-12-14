package com.autoci.ai;

import java.net.URI;
import java.net.http.HttpClient;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.BufferingClientHttpRequestFactory;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Talks to any provider that offers the OpenAI-compatible chat API:
 * a local Ollama, or free cloud tiers such as Groq or Google Gemini.
 */
@Component
@ConditionalOnProperty(name = "autoci.ai.enabled", havingValue = "true")
public class OpenAICompatibleClient implements AIClient {

    private static final Logger log = LoggerFactory.getLogger(OpenAICompatibleClient.class);

    // --- The JSON shapes of the chat API (only the fields we use) ---

    record Message(String role, String content) {
    }

    record ResponseFormat(String type) {
    }

    record ChatRequest(String model, List<Message> messages, double temperature,
            @JsonProperty("response_format") ResponseFormat responseFormat) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ChatResponse(List<Choice> choices) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Choice(Message message) {
    }

    private final RestClient restClient;
    private final String model;
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @Autowired
    public OpenAICompatibleClient(AIProperties properties) {
        this(properties, RestClient.builder().requestFactory(timeoutFactory(properties)));
    }

    /** For tests: lets them pass a builder connected to a fake server. */
    OpenAICompatibleClient(AIProperties properties, RestClient.Builder builder) {
        requireText(properties.baseUrl(), "autoci.ai.base-url");
        requireText(properties.model(), "autoci.ai.model");
        requireSafeKeyTransport(properties);
        this.model = properties.model();
        builder.baseUrl(properties.baseUrl());
        if (properties.hasApiKey()) {
            builder.defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + properties.apiKey());
        }
        this.restClient = builder.build();
        log.info("AI enabled: {}", properties);
    }

    @Override
    public String completeJson(AIPrompt prompt) {
        ChatRequest request = new ChatRequest(model,
                List.of(new Message("system", prompt.system()), new Message("user", prompt.user())),
                0.0, // lowest randomness: answers as repeatable as the model allows
                new ResponseFormat("json_object"));
        long start = System.currentTimeMillis();
        ChatResponse response = send(request);
        log.debug("AI answered in {} ms", System.currentTimeMillis() - start);
        return extractJson(response);
    }

    private ChatResponse send(ChatRequest request) {
        try {
            return restClient.post()
                    .uri("/chat/completions")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(ChatResponse.class);
        } catch (RestClientResponseException e) {
            // Status only: the body may echo our request back.
            throw new AIUnavailableException("AI provider refused the request (HTTP "
                    + e.getStatusCode().value() + ")", e);
        } catch (RestClientException e) {
            throw new AIUnavailableException("Could not reach the AI provider", e);
        }
    }

    /** The answer must be a single JSON object; some models wrap it in ```json fences. */
    private String extractJson(ChatResponse response) {
        if (response == null || response.choices() == null || response.choices().isEmpty()
                || response.choices().getFirst().message() == null) {
            throw new AIResponseException("AI provider returned no answer");
        }
        String content = stripCodeFence(response.choices().getFirst().message().content());
        try {
            JsonNode json = jsonMapper.readTree(content);
            if (!json.isObject()) {
                throw new AIResponseException("AI answer is JSON but not an object");
            }
            return content;
        } catch (JacksonException e) {
            throw new AIResponseException("AI answer is not valid JSON", e);
        }
    }

    static String stripCodeFence(String content) {
        if (content == null) {
            return "";
        }
        String text = content.strip();
        if (text.startsWith("```")) {
            text = text.substring(text.indexOf('\n') + 1);
            if (text.endsWith("```")) {
                text = text.substring(0, text.length() - 3);
            }
        }
        return text.strip();
    }

    /**
     * Applies the timeout, and buffers each request so it is sent with a Content-Length
     * header (some servers and proxies reject bodies sent in chunks). Prompts are small.
     */
    private static ClientHttpRequestFactory timeoutFactory(AIProperties properties) {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(properties.timeout()).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(properties.timeout());
        return new BufferingClientHttpRequestFactory(factory);
    }

    private static void requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(name + " must be set when AI is enabled");
        }
    }

    /** An API key sent over plain http to another machine could be read by anyone on the network. */
    private static void requireSafeKeyTransport(AIProperties properties) {
        URI uri = URI.create(properties.baseUrl());
        boolean local = "localhost".equals(uri.getHost()) || "127.0.0.1".equals(uri.getHost());
        if (properties.hasApiKey() && "http".equals(uri.getScheme()) && !local) {
            throw new IllegalStateException("Refusing to send the API key over plain http; use an https base URL");
        }
    }
}
