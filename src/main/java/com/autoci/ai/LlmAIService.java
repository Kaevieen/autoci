package com.autoci.ai;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import com.autoci.model.AIRecommendation;
import com.autoci.model.ProjectAnalysis;
import com.autoci.model.ProjectInfo;

import tools.jackson.databind.json.JsonMapper;

/** {@link AIService} backed by a large language model through an {@link AIClient}. */
@Service
public class LlmAIService implements AIService {

    private final AIClient client;
    private final ProjectAnalysisParser analysisParser;
    private final CIRecommendationParser recommendationParser;
    private final String analysisPrompt;
    private final String recommendationPrompt;
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    public LlmAIService(AIClient client, ProjectAnalysisParser analysisParser,
            CIRecommendationParser recommendationParser) {
        this.client = client;
        this.analysisParser = analysisParser;
        this.recommendationParser = recommendationParser;
        this.analysisPrompt = loadPrompt("prompts/project-analysis.txt");
        this.recommendationPrompt = loadPrompt("prompts/ci-recommendation.txt");
    }

    @Override
    public ProjectAnalysis analyzeProject(ProjectInfo project, List<String> topLevelEntries) {
        return analysisParser.parse(ask(analysisPrompt, project, topLevelEntries));
    }

    @Override
    public AIRecommendation recommendCI(ProjectInfo project, List<String> topLevelEntries) {
        return recommendationParser.parse(ask(recommendationPrompt, project, topLevelEntries));
    }

    private String ask(String systemPrompt, ProjectInfo project, List<String> topLevelEntries) {
        String facts = jsonMapper.writeValueAsString(facts(project, topLevelEntries));
        return client.completeJson(new AIPrompt(systemPrompt, facts));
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
        facts.put("javaVersion", project.javaVersion());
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
