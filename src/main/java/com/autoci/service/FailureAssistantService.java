package com.autoci.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.autoci.ai.AIService;
import com.autoci.github.GitHubRepository;
import com.autoci.logs.FailureAnalysisService;
import com.autoci.logs.FailureCategory;
import com.autoci.logs.FailureReport;
import com.autoci.model.FailureExplanation;
import com.autoci.rules.FixReviewer;

/**
 * The AI Failure Assistant: rules find the facts, the AI explains them, and
 * AutoCI reviews the AI's fixes. Nothing is ever changed in the project.
 */
@Service
public class FailureAssistantService {

    private final FailureAnalysisService analysis;
    private final AIService ai;
    private final FixReviewer fixReviewer;

    public FailureAssistantService(FailureAnalysisService analysis, AIService ai, FixReviewer fixReviewer) {
        this.analysis = analysis;
        this.ai = ai;
        this.fixReviewer = fixReviewer;
    }

    public FailureAssistance explainLog(String log) {
        return explain(analysis.analyzeLog(log));
    }

    public FailureAssistance explainJob(GitHubRepository repo, long jobId) {
        return explain(analysis.analyzeJob(repo, jobId));
    }

    private FailureAssistance explain(FailureReport report) {
        if (report.category() == FailureCategory.NO_FAILURE_FOUND) {
            // Nothing to explain: don't spend an AI call (or invite a made-up answer).
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "No failure found in this log");
        }
        FailureExplanation explanation = fixReviewer.review(ai.explainFailure(report));
        return new FailureAssistance(report, explanation);
    }
}
