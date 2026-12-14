package com.autoci.controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.autoci.model.AIRecommendation;
import com.autoci.model.ProjectAnalysis;
import com.autoci.service.AIProjectService;
import com.autoci.service.ProjectLocator;
import com.autoci.service.ProjectWorkspace;

/**
 * AI features. Separate from /api/projects/analyze on purpose: AI answers can take
 * many seconds, so the page shows the scanner's results first and AI insights after.
 */
@RestController
@RequestMapping("/api/ai")
public class AIController {

    private final AIProjectService aiProjectService;
    private final ProjectLocator locator;

    public AIController(AIProjectService aiProjectService, ProjectLocator locator) {
        this.aiProjectService = aiProjectService;
        this.locator = locator;
    }

    @PostMapping("/analyze")
    public ProjectAnalysis analyze(@RequestBody ProjectRequest request) {
        try (ProjectWorkspace workspace = locator.open(request.projectPath(), request.repository())) {
            return aiProjectService.analyzeWithAI(workspace.path());
        }
    }

    /** Suggestions only: nothing here changes the generated CI. */
    @PostMapping("/recommend")
    public AIRecommendation recommend(@RequestBody ProjectRequest request) {
        try (ProjectWorkspace workspace = locator.open(request.projectPath(), request.repository())) {
            return aiProjectService.recommendWithAI(workspace.path());
        }
    }
}
