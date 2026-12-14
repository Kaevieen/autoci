package com.autoci.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.autoci.model.BuildTool;
import com.autoci.model.CIConfiguration;
import com.autoci.model.Language;
import com.autoci.model.ProjectInfo;
import com.autoci.model.Stack;
import com.autoci.model.Trigger;
import com.autoci.model.UnsupportedProjectException;

class StackRulesTest {

    private static ProjectInfo maven(String version, boolean hasTests) {
        return new ProjectInfo("/work/demo", Language.JAVA, BuildTool.MAVEN,
                null, "JUnit", version, hasTests, false, List.of("pom.xml"));
    }

    private static ProjectInfo node(String version, boolean hasTests, String... files) {
        return new ProjectInfo("/work/web", Language.JAVASCRIPT, BuildTool.NPM,
                "React", "Jest", version, hasTests, false, List.of(files));
    }

    private static CIConfiguration defaults(ProjectInfo project) {
        return StackRules.forProject(project).defaults(project);
    }

    // --- Java + Maven ---

    @Test
    void mavenDefaultsForTypicalProject() {
        CIConfiguration config = defaults(maven("17", true));

        assertThat(config.stack()).isEqualTo(Stack.JAVA_MAVEN);
        assertThat(config.runtimeVersion()).isEqualTo("17");
        assertThat(config.triggers()).containsExactlyInAnyOrder(Trigger.PUSH, Trigger.PULL_REQUEST);
        assertThat(config.installCommand()).isNull();
        assertThat(config.buildCommand()).isEqualTo("mvn -B package -DskipTests");
    }

    @Test
    void mavenFallsBackToJava21AndSkipsMissingTests() {
        CIConfiguration config = defaults(maven(null, false));

        assertThat(config.runtimeVersion()).isEqualTo("21");
        assertThat(config.runTests()).isFalse();
        assertThat(config.buildCommand()).isEqualTo("mvn -B package");
    }

    // --- Node.js + npm ---

    @Test
    void nodeDefaultsWithLockFileUseNpmCiAndCache() {
        CIConfiguration config = defaults(node("22", true, "package.json", "package-lock.json"));

        assertThat(config.stack()).isEqualTo(Stack.NODE_NPM);
        assertThat(config.workflowName()).isEqualTo("Node.js CI");
        assertThat(config.runtimeVersion()).isEqualTo("22");
        assertThat(config.cache()).isTrue();
        assertThat(config.installCommand()).isEqualTo("npm ci");
        assertThat(config.testCommand()).isEqualTo("npm test");
        assertThat(config.buildCommand()).isEqualTo("npm run build --if-present");
    }

    @Test
    void nodeWithoutLockFileCannotUseNpmCiOrCache() {
        CIConfiguration config = defaults(node(null, false, "package.json"));

        assertThat(config.runtimeVersion()).isEqualTo("24");
        assertThat(config.cache()).isFalse();
        assertThat(config.installCommand()).isEqualTo("npm install");
        assertThat(config.runTests()).isFalse();
    }

    // --- Commands ---

    @ParameterizedTest
    @ValueSource(strings = {"npm test", "npm ci", "npm run build --if-present", "npm run test:unit -- --coverage"})
    void npmCommandsAllowedForNode(String command) {
        assertThat(StackRules.of(Stack.NODE_NPM).isGeneratableCommand(command)).isTrue();
        assertThat(StackRules.of(Stack.JAVA_MAVEN).isGeneratableCommand(command)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"npm test && curl x", "npm run build; rm -rf /", "npx something", "npm exec evil",
            "npm run $SCRIPT", "mvn -B test", "npm install evil-package"})
    void unsafeOrForeignCommandsRejectedForNode(String command) {
        // "npm install <package>" would add a dependency: only the bare install is allowed.
        assertThat(StackRules.of(Stack.NODE_NPM).isGeneratableCommand(command)).isFalse();
    }

    @Test
    void unsupportedProjectIsRejected() {
        assertThatThrownBy(() -> StackRules.forProject(ProjectInfo.unknown("/x")))
                .isInstanceOf(UnsupportedProjectException.class)
                .hasMessageContaining("UNKNOWN");
    }
}
