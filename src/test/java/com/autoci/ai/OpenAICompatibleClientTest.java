package com.autoci.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.headerDoesNotExist;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** Uses a fake HTTP server: no real AI provider or network is needed. */
class OpenAICompatibleClientTest {

    private static final String BASE_URL = "http://localhost:11434/v1";
    private static final AIPrompt PROMPT = new AIPrompt("Answer in JSON.", "{\"language\":\"JAVA\"}");

    private MockRestServiceServer server;

    private OpenAICompatibleClient client(String apiKey) {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        return new OpenAICompatibleClient(
                new AIProperties(true, BASE_URL, "test-model", apiKey, Duration.ofSeconds(5)), builder);
    }

    /** A chat API response whose answer text is {@code content}. */
    private static String chatResponse(String content) {
        String escaped = content.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
        return "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":\"" + escaped + "\"}}]}";
    }

    @Test
    void sendsAChatRequestAndReturnsTheJsonAnswer() {
        OpenAICompatibleClient client = client("");
        server.expect(requestTo(BASE_URL + "/chat/completions"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.model").value("test-model"))
                .andExpect(jsonPath("$.temperature").value(0.0))
                .andExpect(jsonPath("$.response_format.type").value("json_object"))
                .andExpect(jsonPath("$.messages[0].role").value("system"))
                .andExpect(jsonPath("$.messages[1].content").value("{\"language\":\"JAVA\"}"))
                .andExpect(headerDoesNotExist("Authorization"))
                .andRespond(withSuccess(chatResponse("{\"runTests\": true}"), MediaType.APPLICATION_JSON));

        assertThat(client.completeJson(PROMPT)).isEqualTo("{\"runTests\": true}");
        server.verify();
    }

    @Test
    void sendsTheApiKeyAsBearerToken() {
        OpenAICompatibleClient client = client("test-key");
        server.expect(header("Authorization", "Bearer test-key"))
                .andRespond(withSuccess(chatResponse("{}"), MediaType.APPLICATION_JSON));

        client.completeJson(PROMPT);
        server.verify();
    }

    @Test
    void stripsMarkdownCodeFences() {
        OpenAICompatibleClient client = client("");
        server.expect(requestTo(BASE_URL + "/chat/completions"))
                .andRespond(withSuccess(chatResponse("```json\n{\"a\": 1}\n```"), MediaType.APPLICATION_JSON));

        assertThat(client.completeJson(PROMPT)).isEqualTo("{\"a\": 1}");
    }

    @Test
    void rejectsAnswerThatIsNotJson() {
        OpenAICompatibleClient client = client("");
        server.expect(requestTo(BASE_URL + "/chat/completions"))
                .andRespond(withSuccess(chatResponse("Sure! Here are my thoughts..."), MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.completeJson(PROMPT))
                .isInstanceOf(AIResponseException.class)
                .hasMessageContaining("not valid JSON");
    }

    @Test
    void rejectsJsonThatIsNotAnObject() {
        OpenAICompatibleClient client = client("");
        server.expect(requestTo(BASE_URL + "/chat/completions"))
                .andRespond(withSuccess(chatResponse("[1, 2]"), MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.completeJson(PROMPT)).isInstanceOf(AIResponseException.class);
    }

    @Test
    void rejectsEmptyResponse() {
        OpenAICompatibleClient client = client("");
        server.expect(requestTo(BASE_URL + "/chat/completions"))
                .andRespond(withSuccess("{\"choices\":[]}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.completeJson(PROMPT))
                .isInstanceOf(AIResponseException.class)
                .hasMessageContaining("no answer");
    }

    @Test
    void providerErrorBecomesUnavailable() {
        OpenAICompatibleClient client = client("");
        server.expect(requestTo(BASE_URL + "/chat/completions")).andRespond(withServerError());

        assertThatThrownBy(() -> client.completeJson(PROMPT))
                .isInstanceOf(AIUnavailableException.class)
                .hasMessageContaining("HTTP 500");
    }

    @Test
    void refusesToSendKeyOverPlainHttpToAnotherMachine() {
        AIProperties unsafe = new AIProperties(true, "http://ai.example.com/v1", "m", "key", Duration.ofSeconds(5));

        assertThatThrownBy(() -> new OpenAICompatibleClient(unsafe, RestClient.builder()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("https");
    }

    @Test
    void propertiesNeverPrintTheKey() {
        AIProperties properties = new AIProperties(true, BASE_URL, "m", "super-secret", Duration.ofSeconds(5));

        assertThat(properties.toString()).doesNotContain("super-secret").contains("apiKey=****");
    }
}
