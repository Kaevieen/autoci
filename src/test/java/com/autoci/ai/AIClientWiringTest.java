package com.autoci.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** With default settings AI is off, and the app still starts and works. */
@SpringBootTest
class AIClientWiringTest {

    @Autowired
    private AIClient aiClient;

    @Test
    void aiIsDisabledByDefault() {
        assertThat(aiClient).isInstanceOf(DisabledAIClient.class);
        assertThatThrownBy(() -> aiClient.completeJson(new AIPrompt("s", "u")))
                .isInstanceOf(AIUnavailableException.class)
                .hasMessageContaining("AI_ENABLED=true");
    }
}
