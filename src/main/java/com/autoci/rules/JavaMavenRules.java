package com.autoci.rules;

import java.util.List;
import java.util.Set;

import com.autoci.model.CIConfiguration;
import com.autoci.model.ProjectInfo;
import com.autoci.model.Stack;
import com.autoci.model.Trigger;

/** Java + Maven. */
final class JavaMavenRules implements StackRules {

    static final JavaMavenRules INSTANCE = new JavaMavenRules();
    static final String DEFAULT_VERSION = "21";

    private JavaMavenRules() {
    }

    @Override
    public Stack stack() {
        return Stack.JAVA_MAVEN;
    }

    @Override
    public CIConfiguration defaults(ProjectInfo project) {
        boolean runTests = project.hasTests();
        return new CIConfiguration(Stack.JAVA_MAVEN, "Java CI", "main", Set.of(Trigger.PUSH, Trigger.PULL_REQUEST),
                project.runtimeVersion() != null ? project.runtimeVersion() : DEFAULT_VERSION,
                true, null, runTests, "mvn -B test",
                // Tests already ran in their own step; don't run them twice.
                runTests ? "mvn -B package -DskipTests" : "mvn -B package");
    }

    @Override
    public String runtimeName() {
        return "Java";
    }

    @Override
    public List<String> supportedVersions() {
        return CIPolicy.SUPPORTED_JAVA_VERSIONS;
    }

    @Override
    public String versionSource() {
        return "pom.xml";
    }

    /**
     * Plain mvn only: the scanner does not check whether a project includes the
     * Maven wrapper, so ./mvnw could fail in CI.
     */
    @Override
    public boolean isGeneratableCommand(String command) {
        return CIPolicy.isMavenCommand(command) && (command.equals("mvn") || command.startsWith("mvn "));
    }

    @Override
    public String commandRule() {
        return "Only a single plain mvn command is allowed (no ./mvnw, &&, ;, |, $ or line breaks)";
    }

    @Override
    public boolean canCache(ProjectInfo project) {
        return true;
    }

    @Override
    public String template() {
        return "github-actions/java-maven.yml";
    }
}
