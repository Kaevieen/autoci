package com.autoci.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.autoci.github.GitHubRepository;
import com.autoci.model.AIRecommendation;
import com.autoci.model.ProjectAnalysis;
import com.autoci.scanner.InvalidProjectPathException;
import com.autoci.service.AIProjectService;
import com.autoci.service.FailureAssistance;
import com.autoci.service.FailureAssistantService;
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
    private final FailureAssistantService failureAssistant;

    public AIController(AIProjectService aiProjectService, ProjectLocator locator,
            FailureAssistantService failureAssistant) {
        this.aiProjectService = aiProjectService;
        this.locator = locator;
        this.failureAssistant = failureAssistant;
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

    /** Explains a failed CI job and suggests fixes. Advice only: nothing in the project is changed. */
    @PostMapping("/explain-failure")
    public FailureAssistance explainFailure(@RequestBody FailureRequest request) {
        boolean hasLog = request.log() != null && !request.log().isBlank();
        boolean hasJob = request.repository() != null || request.jobId() != null;
        if (hasLog == hasJob) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Give either a log, or a repository and jobId");
        }
        if (hasLog) {
            if (request.log().length() > LogController.MAX_LOG_CHARS) {
                throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE, "Log is too large (max 5 MB): paste its end");
            }
            return failureAssistant.explainLog(request.log());
        }
        if (request.jobId() == null || request.jobId() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid job id");
        }
        GitHubRepository repo;
        try {
            repo = GitHubRepository.parse(request.repository());
        } catch (IllegalArgumentException e) {
            throw new InvalidProjectPathException(e.getMessage());
        }
        return failureAssistant.explainJob(repo, request.jobId());
    }
}
