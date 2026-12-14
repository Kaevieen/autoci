package com.autoci.model;

import java.util.Objects;
import java.util.Set;

/**
 * Everything a CI generator needs to know, already decided by the Rules Engine
 * from scanner facts (and, optionally, accepted AI suggestions). Generators only
 * ever see this validated, structured form.
 *
 * @param stack          which template and tools to use
 * @param workflowName   name shown in the CI platform's UI
 * @param branch         branch that triggers the pipeline
 * @param triggers       events that start a run; at least one
 * @param runtimeVersion e.g. "21" (Java) or "24" (Node.js)
 * @param cache          cache downloaded dependencies between runs
 * @param installCommand dependency install step (e.g. "npm ci"), or null if the build tool needs none
 * @param runTests       include a test step
 * @param testCommand    command for the test step
 * @param buildCommand   command for the build step
 */
public record CIConfiguration(
        Stack stack,
        String workflowName,
        String branch,
        Set<Trigger> triggers,
        String runtimeVersion,
        boolean cache,
        String installCommand,
        boolean runTests,
        String testCommand,
        String buildCommand) {

    public CIConfiguration {
        Objects.requireNonNull(stack, "stack must not be null");
        Objects.requireNonNull(workflowName, "workflowName must not be null");
        Objects.requireNonNull(branch, "branch must not be null");
        Objects.requireNonNull(runtimeVersion, "runtimeVersion must not be null");
        Objects.requireNonNull(testCommand, "testCommand must not be null");
        Objects.requireNonNull(buildCommand, "buildCommand must not be null");
        if (triggers == null || triggers.isEmpty()) {
            throw new IllegalArgumentException("At least one trigger is required");
        }
        triggers = Set.copyOf(triggers);
    }
}
