package com.autoci.ai;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Used when AI is turned off (the default). Every call fails with a clear message. */
@Component
@ConditionalOnProperty(name = "autoci.ai.enabled", havingValue = "false", matchIfMissing = true)
public class DisabledAIClient implements AIClient {

    @Override
    public String completeJson(AIPrompt prompt) {
        throw new AIUnavailableException("AI is turned off; set AI_ENABLED=true to use it");
    }
}
