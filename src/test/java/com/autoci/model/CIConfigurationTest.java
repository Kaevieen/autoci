package com.autoci.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

class CIConfigurationTest {

    private static ProjectInfo mavenProject(String javaVersion, boolean hasTests) {
        return new ProjectInfo("/work/demo", Language.JAVA, BuildTool.MAVEN,
                null, "JUnit", javaVersion, hasTests, false, List.of("pom.xml"));
    }

    @Test
    void defaultsForTypicalProject() {
        CIConfiguration config = CIConfiguration.defaultFor(mavenProject("17", true));

        assertThat(config.javaVersion()).isEqualTo("17");
        assertThat(config.triggers()).containsExactlyInAnyOrder(Trigger.PUSH, Trigger.PULL_REQUEST);
        assertThat(config.runTests()).isTrue();
        assertThat(config.buildCommand()).isEqualTo("mvn -B package -DskipTests");
    }

    @Test
    void missingJavaVersionFallsBackTo21() {
        assertThat(CIConfiguration.defaultFor(mavenProject(null, true)).javaVersion()).isEqualTo("21");
    }

    @Test
    void projectWithoutTestsSkipsTestStep() {
        CIConfiguration config = CIConfiguration.defaultFor(mavenProject("21", false));

        assertThat(config.runTests()).isFalse();
        assertThat(config.buildCommand()).isEqualTo("mvn -B package");
    }

    @Test
    void unsupportedProjectIsRejected() {
        assertThatThrownBy(() -> CIConfiguration.defaultFor(ProjectInfo.unknown("/x")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("UNKNOWN");
    }

    @Test
    void requiresAtLeastOneTrigger() {
        assertThatThrownBy(() -> new CIConfiguration("CI", "main", Set.of(), "21",
                true, true, "mvn test", "mvn package"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("trigger");
    }
}
