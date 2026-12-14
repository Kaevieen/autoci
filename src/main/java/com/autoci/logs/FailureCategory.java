package com.autoci.logs;

/** The kind of CI failure, with a short deterministic hint on where to look. */
public enum FailureCategory {

    VERSION_MISMATCH("Runtime version mismatch",
            "The Java or Node.js version in CI differs from what the project needs: compare the version in the workflow with pom.xml, or with package.json \"engines\" and .nvmrc."),
    DEPENDENCY_RESOLUTION("Dependency resolution failed",
            "A dependency could not be installed: check its name and version and the registry. For npm, make sure package-lock.json matches package.json (run npm install and commit the lock file)."),
    COMPILATION_ERROR("Compilation failed",
            "The code does not compile in CI: see the file and line in the errors below. Check that it builds locally with a clean checkout."),
    OUT_OF_MEMORY("Out of memory",
            "The build ran out of memory: lower parallelism, or raise the limit (MAVEN_OPTS=-Xmx... for Maven, NODE_OPTIONS=--max-old-space-size=... for Node.js)."),
    TEST_FAILURE("Tests failed",
            "One or more tests failed: run the listed tests locally. Tests that pass locally may depend on time zone, file order or network."),
    TIMEOUT("Timed out or cancelled",
            "The job was cancelled or exceeded its time limit: look for a hanging test or a step waiting for input."),
    PERMISSION_DENIED("Permission denied",
            "A file could not be run or read: for a script such as ./mvnw, run 'git update-index --chmod=+x <file>' and commit."),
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
