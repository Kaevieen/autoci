package com.autoci.ai;

import java.util.List;

import com.autoci.model.ProjectAnalysis;
import com.autoci.model.ProjectInfo;

/**
 * The questions AutoCI asks an AI. Each answer comes back validated and structured.
 *
 * <p>Later phases add more operations (CI recommendations, failure analysis).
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
}
