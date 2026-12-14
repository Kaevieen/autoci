package com.autoci.controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.autoci.model.ProjectAnalysis;
import com.autoci.service.ProjectAnalysisService;

/**
 * AI features. Separate from /api/projects/analyze on purpose: AI answers can take
 * many seconds, so the page shows the scanner's results first and AI insights after.
 */
@RestController
@RequestMapping("/api/ai")
public class AIController {

    private final ProjectAnalysisService analysisService;

    public AIController(ProjectAnalysisService analysisService) {
        this.analysisService = analysisService;
    }

    @PostMapping("/analyze")
    public ProjectAnalysis analyze(@RequestBody ProjectRequest request) {
        return analysisService.analyzeWithAI(request.toPath());
    }
}
