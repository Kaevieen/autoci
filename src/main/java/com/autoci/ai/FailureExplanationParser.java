package com.autoci.ai;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

import org.springframework.stereotype.Component;

import com.autoci.model.Confidence;
import com.autoci.model.FailureExplanation;
import com.autoci.model.SuggestedFix;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** Checks the shape and size of the AI's failure explanation, and cleans its text. */
@Component
public class FailureExplanationParser {

    static final int MAX_TEXT = 400;
    static final int MAX_TITLE = 120;
    static final int MAX_DETAILS = 1500;
    static final int MAX_FIXES = 3;

    @JsonIgnoreProperties(ignoreUnknown = true)
    record RawFix(String title, String details) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record RawExplanation(String summary, String likelyCause, String confidence, List<RawFix> fixes) {
    }

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    public FailureExplanation parse(String json) {
        RawExplanation raw;
        try {
            raw = jsonMapper.readValue(json, RawExplanation.class);
        } catch (JacksonException e) {
            throw new AIResponseException("AI failure explanation does not have the expected shape", e);
        }
        String summary = AITextCleaner.clean(raw.summary(), MAX_TEXT);
        if (summary.isEmpty()) {
            throw new AIResponseException("AI failure explanation has no summary");
        }
        List<SuggestedFix> fixes = raw.fixes() == null ? List.of() : raw.fixes().stream()
                .filter(Objects::nonNull)
                .map(fix -> new SuggestedFix(AITextCleaner.clean(fix.title(), MAX_TITLE),
                        AITextCleaner.cleanMultiline(fix.details(), MAX_DETAILS), List.of()))
                .filter(fix -> !fix.title().isEmpty() || !fix.details().isEmpty())
                .limit(MAX_FIXES)
                .toList();
        return new FailureExplanation(summary, AITextCleaner.clean(raw.likelyCause(), MAX_TEXT),
                confidence(raw.confidence()), fixes);
    }

    private static Confidence confidence(String value) {
        if (value == null) {
            return Confidence.LOW;
        }
        try {
            return Confidence.valueOf(value.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return Confidence.LOW;
        }
    }
}
