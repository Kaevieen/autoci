package com.autoci.model;

import java.util.List;
import java.util.Objects;

/**
 * The AI's interpretation of a project, already checked and cleaned.
 *
 * <p>Advisory only: shown to the user, never used to change the generated CI.
 *
 * @param summary      one or two sentences on what the project is
 * @param projectType  broad classification; OTHER when unsure
 * @param observations short points relevant to CI, at most 5
 */
public record ProjectAnalysis(String summary, ProjectType projectType, List<String> observations) {

    public ProjectAnalysis {
        Objects.requireNonNull(summary, "summary must not be null");
        Objects.requireNonNull(projectType, "projectType must not be null");
        observations = observations == null ? List.of() : List.copyOf(observations);
    }
}
