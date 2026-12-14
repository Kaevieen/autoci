package com.autoci.ai;

import java.util.List;

import com.autoci.logs.FailureReport;
import com.autoci.model.AIRecommendation;
import com.autoci.model.FailureExplanation;
import com.autoci.model.ProjectAnalysis;
import com.autoci.model.ProjectInfo;

/**
 * The questions AutoCI asks an AI. Each answer comes back validated and structured.
 */
public interface AIService {

    /**
     * Interprets the scanner's findings.
     *
     * @param project         what the scanner detected
     * @param topLevelEntries names in the project root, folders ending in "/"
     * @throws AIException if AI is unavailable or answers unusably
     */
    ProjectAnalysis analyzeProject(ProjectInfo project, List<String> topLevelEntries);

    /**
     * Suggests CI settings. The result is only a suggestion: the Rules Engine decides what is used.
     *
     * @throws AIException if AI is unavailable or answers unusably
     */
    AIRecommendation recommendCI(ProjectInfo project, List<String> topLevelEntries);

    /**
     * Explains a failure found by the log parser and suggests fixes for the user to review.
     *
     * @throws AIException if AI is unavailable or answers unusably
     */
    FailureExplanation explainFailure(FailureReport report);
}
