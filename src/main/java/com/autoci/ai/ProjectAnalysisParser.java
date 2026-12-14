package com.autoci.ai;

import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Component;

import com.autoci.model.ProjectAnalysis;
import com.autoci.model.ProjectType;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Turns the AI's JSON answer into a {@link ProjectAnalysis}, never trusting it:
 * wrong types are rejected, unknown values fall back, long text is shortened.
 */
@Component
public class ProjectAnalysisParser {

    static final int MAX_SUMMARY = 500;
    static final int MAX_OBSERVATION = 200;
    static final int MAX_OBSERVATIONS = 5;

    /** The answer as the AI sent it, before any checks. Extra fields are ignored. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record RawAnalysis(String summary, String projectType, List<String> observations) {
    }

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    public ProjectAnalysis parse(String json) {
        RawAnalysis raw;
        try {
            raw = jsonMapper.readValue(json, RawAnalysis.class);
        } catch (JacksonException e) {
            throw new AIResponseException("AI analysis does not have the expected shape", e);
        }
        String summary = clean(raw.summary(), MAX_SUMMARY);
        if (summary.isEmpty()) {
            throw new AIResponseException("AI analysis has no summary");
        }
        return new ProjectAnalysis(summary, projectType(raw.projectType()), observations(raw.observations()));
    }

    private static ProjectType projectType(String value) {
        if (value == null) {
            return ProjectType.OTHER;
        }
        try {
            return ProjectType.valueOf(value.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return ProjectType.OTHER;
        }
    }

    private static List<String> observations(List<String> values) {
        if (values == null) {
            return List.of();
        }
        return values.stream()
                .map(value -> clean(value, MAX_OBSERVATION))
                .filter(value -> !value.isEmpty())
                .limit(MAX_OBSERVATIONS)
                .toList();
    }

    /** Removes control characters, trims, and shortens to {@code max} characters. */
    static String clean(String value, int max) {
        if (value == null) {
            return "";
        }
        String text = value.replaceAll("\\p{Cntrl}", " ").strip();
        return text.length() <= max ? text : text.substring(0, max - 1).strip() + "…";
    }
}
