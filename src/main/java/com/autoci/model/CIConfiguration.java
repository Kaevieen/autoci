package com.autoci.model;

import java.util.Objects;
import java.util.Set;

/**
 * Everything a CI generator needs to know, already decided.
 *
 * <p>Today it is built from scanner results by {@link #defaultFor(ProjectInfo)}.
 * Later the Rules Engine will build it from scanner results plus AI recommendations.
 * Either way, generators only ever see this validated, structured form.
 *
 * @param workflowName name shown in the CI platform's UI
 * @param branch       branch that triggers the pipeline
 * @param triggers     events that start a run; at least one
 * @param javaVersion  e.g. "21"
 * @param mavenCache   cache downloaded dependencies between runs
 * @param runTests     include a test step
 * @param testCommand  command for the test step
 * @param buildCommand command for the build step
 */
public record CIConfiguration(
        String workflowName,
        String branch,
        Set<Trigger> triggers,
        String javaVersion,
        boolean mavenCache,
        boolean runTests,
        String testCommand,
        String buildCommand) {

    static final String DEFAULT_JAVA_VERSION = "21";

    public CIConfiguration {
        Objects.requireNonNull(workflowName, "workflowName must not be null");
        Objects.requireNonNull(branch, "branch must not be null");
        Objects.requireNonNull(javaVersion, "javaVersion must not be null");
        Objects.requireNonNull(testCommand, "testCommand must not be null");
        Objects.requireNonNull(buildCommand, "buildCommand must not be null");
        if (triggers == null || triggers.isEmpty()) {
            throw new IllegalArgumentException("At least one trigger is required");
        }
        triggers = Set.copyOf(triggers);
    }

    /** Sensible defaults for a supported project, using only what the scanner detected. */
    public static CIConfiguration defaultFor(ProjectInfo project) {
        Objects.requireNonNull(project, "project must not be null");
        if (!project.isSupported()) {
            throw new UnsupportedProjectException("No CI defaults for "
                    + project.language() + " + " + project.buildTool() + " projects yet");
        }
        boolean runTests = project.hasTests();
        return new CIConfiguration(
                "Java CI",
                "main",
                Set.of(Trigger.PUSH, Trigger.PULL_REQUEST),
                project.javaVersion() != null ? project.javaVersion() : DEFAULT_JAVA_VERSION,
                true,
                runTests,
                "mvn -B test",
                // Tests already ran in their own step; don't run them twice.
                runTests ? "mvn -B package -DskipTests" : "mvn -B package");
    }
}
