package com.autoci.ai;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import com.autoci.logs.FailureReport;
import com.autoci.model.AIRecommendation;
import com.autoci.model.FailureExplanation;
import com.autoci.model.ProjectAnalysis;
import com.autoci.model.ProjectInfo;
import com.autoci.security.SecretRedactor;

import tools.jackson.databind.json.JsonMapper;

/** {@link AIService} backed by a large language model through an {@link AIClient}. */
@Service
public class LlmAIService implements AIService {

    private final AIClient client;
    private final ProjectAnalysisParser analysisParser;
    private final CIRecommendationParser recommendationParser;
    private final FailureExplanationParser failureParser;
    private final SecretRedactor redactor;
    private final String analysisPrompt;
    private final String recommendationPrompt;
    private final String failurePrompt;
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    public LlmAIService(AIClient client, ProjectAnalysisParser analysisParser,
            CIRecommendationParser recommendationParser, FailureExplanationParser failureParser,
            SecretRedactor redactor) {
        this.client = client;
        this.analysisParser = analysisParser;
        this.recommendationParser = recommendationParser;
        this.failureParser = failureParser;
        this.redactor = redactor;
        this.analysisPrompt = loadPrompt("prompts/project-analysis.txt");
        this.recommendationPrompt = loadPrompt("prompts/ci-recommendation.txt");
        this.failurePrompt = loadPrompt("prompts/failure-explanation.txt");
    }

    @Override
    public ProjectAnalysis analyzeProject(ProjectInfo project, List<String> topLevelEntries) {
        return analysisParser.parse(ask(analysisPrompt, project, topLevelEntries));
    }

    @Override
    public AIRecommendation recommendCI(ProjectInfo project, List<String> topLevelEntries) {
        return recommendationParser.parse(ask(recommendationPrompt, project, topLevelEntries));
    }

    @Override
    public FailureExplanation explainFailure(FailureReport report) {
        return failureParser.parse(send(failurePrompt, failureFacts(report)));
    }

    /** The parser's findings only: never the full log, never the hint text (the AI should judge for itself). */
    private static Map<String, Object> failureFacts(FailureReport report) {
        Map<String, Object> facts = new LinkedHashMap<>();
        facts.put("category", report.category());
        facts.put("failedStep", report.failedStep());
        facts.put("failedTests", report.failedTests());
        facts.put("errorLines", report.errorLines());
        facts.put("logExcerpt", report.excerpt());
        return facts;
    }

    private String ask(String systemPrompt, ProjectInfo project, List<String> topLevelEntries) {
        return send(systemPrompt, facts(project, topLevelEntries));
    }

    /**
     * The single exit to the AI provider: every question goes through here, and
     * is redacted here, whatever earlier steps already masked. File names or log
     * lines can contain secrets too.
     */
    private String send(String systemPrompt, Map<String, Object> facts) {
        String json = redactor.redact(jsonMapper.writeValueAsString(facts));
        return client.completeJson(new AIPrompt(systemPrompt, json));
    }

    /**
     * Only what the AI needs. The folder path is left out on purpose:
     * it often contains the user's name and tells the AI nothing useful.
     */
    private static Map<String, Object> facts(ProjectInfo project, List<String> topLevelEntries) {
        Map<String, Object> facts = new LinkedHashMap<>();
        facts.put("language", project.language());
        facts.put("buildTool", project.buildTool());
        facts.put("framework", project.framework());
        facts.put("testFramework", project.testFramework());
        facts.put("runtimeVersion", project.runtimeVersion());
        facts.put("hasTests", project.hasTests());
        facts.put("hasDocker", project.hasDocker());
        facts.put("detectedFiles", project.detectedFiles());
        facts.put("topLevelEntries", topLevelEntries);
        return facts;
    }

    private static String loadPrompt(String path) {
        try {
            return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Missing prompt file " + path, e);
        }
    }
}
