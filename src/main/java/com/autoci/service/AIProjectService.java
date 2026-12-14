package com.autoci.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.autoci.ai.AIService;
import com.autoci.model.AIRecommendation;
import com.autoci.model.ProjectAnalysis;
import com.autoci.model.ProjectInfo;
import com.autoci.scanner.ProjectScanner;

/** Scans a project, then asks the AI about what the scanner found. */
@Service
public class AIProjectService {

    private static final Logger log = LoggerFactory.getLogger(AIProjectService.class);

    static final int MAX_ENTRIES = 50;

    private final ProjectScanner scanner;
    private final AIService aiService;

    public AIProjectService(ProjectScanner scanner, AIService aiService) {
        this.scanner = scanner;
        this.aiService = aiService;
    }

    public ProjectAnalysis analyzeWithAI(Path projectRoot) {
        ProjectInfo project = scanner.scan(projectRoot);
        return aiService.analyzeProject(project, topLevelEntries(Path.of(project.projectPath())));
    }

    public AIRecommendation recommendWithAI(Path projectRoot) {
        ProjectInfo project = scanner.scan(projectRoot);
        return aiService.recommendCI(project, topLevelEntries(Path.of(project.projectPath())));
    }

    /**
     * Names (never contents) in the project root, sorted, folders ending in "/".
     * Hidden entries such as .env or .git are skipped.
     */
    static List<String> topLevelEntries(Path root) {
        try (Stream<Path> entries = Files.list(root)) {
            return entries
                    .filter(path -> !path.getFileName().toString().startsWith("."))
                    .map(path -> path.getFileName() + (Files.isDirectory(path) ? "/" : ""))
                    .sorted()
                    .limit(MAX_ENTRIES)
                    .toList();
        } catch (IOException e) {
            log.warn("Could not list {}: {}", root, e.getMessage());
            return List.of();
        }
    }
}
