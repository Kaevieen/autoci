package com.autoci.security;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** The protections through the full Spring stack, as a browser would meet them. */
@SpringBootTest(properties = {"autoci.github.token=", "autoci.ai.enabled=false"})
@AutoConfigureMockMvc
class SecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void pageIsServedWithSecurityHeaders() throws Exception {
        mockMvc.perform(get("/").header("Host", "localhost:8080"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Security-Policy", containsString("script-src 'self'")))
                .andExpect(header().string("Content-Security-Policy", containsString("frame-ancestors 'none'")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"));
    }

    @Test
    void apiAnswersAreNotCached() throws Exception {
        mockMvc.perform(get("/api/health")).andExpect(header().string("Cache-Control", "no-store"));
    }

    @Test
    void anotherWebsiteCannotCreatePullRequests() throws Exception {
        mockMvc.perform(post("/api/github/pull-request")
                        .header("Host", "localhost:8080")
                        .header("Origin", "https://evil.example")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"repository\": \"octo/app\", \"content\": \"x\"}"))
                .andExpect(status().isForbidden())
                .andExpect(header().string("Content-Security-Policy", containsString("default-src")));
    }

    @Test
    void rebindingHostIsRefused() throws Exception {
        mockMvc.perform(get("/api/health").header("Host", "attacker.example:8080"))
                .andExpect(status().isForbidden());
    }

    @Test
    void ownPageMayCallTheApi() throws Exception {
        mockMvc.perform(post("/api/ci/validate")
                        .header("Host", "localhost:8080")
                        .header("Origin", "http://localhost:8080")
                        .header("Sec-Fetch-Site", "same-origin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\": \"name: x\"}"))
                .andExpect(status().isOk());
    }
}
