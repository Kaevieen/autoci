package com.autoci.logs;

/** The kind of CI failure, with a short deterministic hint on where to look. */
public enum FailureCategory {

    JAVA_VERSION_MISMATCH("Java version mismatch",
            "The JDK in CI differs from the version the project targets: compare java-version in the workflow with the release/source setting in pom.xml."),
    DEPENDENCY_RESOLUTION("Dependency resolution failed",
            "Maven could not download a dependency or plugin: check its name and version, the repository URLs, and whether a private repository needs credentials."),
    COMPILATION_ERROR("Compilation failed",
            "The code does not compile in CI: see the file and line in the errors below. Check that it builds locally with a clean checkout."),
    OUT_OF_MEMORY("Out of memory",
            "The build ran out of memory: lower parallelism or raise the heap with MAVEN_OPTS=-Xmx..."),
    TEST_FAILURE("Tests failed",
            "One or more tests failed: run the listed tests locally. Tests that pass locally may depend on time zone, file order or network."),
    TIMEOUT("Timed out or cancelled",
            "The job was cancelled or exceeded its time limit: look for a hanging test or a step waiting for input."),
    PERMISSION_DENIED("Permission denied",
            "A file could not be run or read: for ./mvnw run 'git update-index --chmod=+x mvnw' and commit."),
    COMMAND_NOT_FOUND("Command not found",
            "A command is missing on the runner: install it in an earlier step or use a setup action."),
    UNKNOWN("Unrecognized failure",
            "AutoCI could not classify this failure: read the error lines and the excerpt below."),
    NO_FAILURE_FOUND("No failure found",
            "The log contains no errors. Is it the log of a failed job, and is it complete?");

    private final String title;
    private final String hint;

    FailureCategory(String title, String hint) {
        this.title = title;
        this.hint = hint;
    }

    public String title() {
        return title;
    }

    public String hint() {
        return hint;
    }
}
