package com.autoci.ai;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.autoci.model.AIRecommendation;
import com.autoci.model.Trigger;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Checks the SHAPE of the AI's CI recommendation. Whether the values are allowed
 * (supported Java version, safe command...) is the Rules Engine's job, not this one's.
 */
@Component
public class CIRecommendationParser {

    static final int MAX_REASON = 200;
    static final int MAX_REASONS = 5;

    @JsonIgnoreProperties(ignoreUnknown = true)
    record RawRecommendation(List<String> triggers, String javaVersion, Boolean runTests,
            Boolean useMavenCache, String testCommand, String buildCommand, List<String> reasons) {
    }

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    public AIRecommendation parse(String json) {
        RawRecommendation raw;
        try {
            raw = jsonMapper.readValue(json, RawRecommendation.class);
        } catch (JacksonException e) {
            throw new AIResponseException("AI recommendation does not have the expected shape", e);
        }
        return new AIRecommendation(
                triggers(raw.triggers()),
                strip(raw.javaVersion()),
                raw.runTests(),
                raw.useMavenCache(),
                strip(raw.testCommand()),
                strip(raw.buildCommand()),
                reasons(raw.reasons()));
    }

    /** "push" and "pull_request" (any case, - or _) are understood; anything else is dropped. */
    private static Set<Trigger> triggers(List<String> values) {
        Set<Trigger> triggers = EnumSet.noneOf(Trigger.class);
        if (values != null) {
            for (String value : values) {
                if (value == null) {
                    continue;
                }
                switch (value.strip().toLowerCase(Locale.ROOT).replace('-', '_')) {
                    case "push" -> triggers.add(Trigger.PUSH);
                    case "pull_request" -> triggers.add(Trigger.PULL_REQUEST);
                    default -> { /* unknown or unsupported trigger: never applied */ }
                }
            }
        }
        return triggers;
    }

    /** Only outer spaces are removed; the value itself is left untouched for the Rules Engine. */
    private static String strip(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static List<String> reasons(List<String> values) {
        if (values == null) {
            return List.of();
        }
        return values.stream()
                .map(value -> AITextCleaner.clean(value, MAX_REASON))
                .filter(value -> !value.isEmpty())
                .limit(MAX_REASONS)
                .toList();
    }
}
