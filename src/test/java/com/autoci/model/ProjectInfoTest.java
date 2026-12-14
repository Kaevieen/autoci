package com.autoci.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class ProjectInfoTest {

    private static ProjectInfo javaMavenProject(List<String> files) {
        return new ProjectInfo("my-project", Language.JAVA, BuildTool.MAVEN,
                "Spring Boot", "JUnit", "21", true, false, files);
    }

    @Test
    void javaMavenProjectIsSupported() {
        assertThat(javaMavenProject(List.of("pom.xml")).isSupported()).isTrue();
    }

    @Test
    void unknownProjectIsNotSupported() {
        ProjectInfo info = ProjectInfo.unknown("empty-folder");

        assertThat(info.isSupported()).isFalse();
        assertThat(info.language()).isEqualTo(Language.UNKNOWN);
        assertThat(info.detectedFiles()).isEmpty();
    }

    @Test
    void detectedFilesCannotBeChangedFromOutside() {
        List<String> files = new ArrayList<>(List.of("pom.xml"));
        ProjectInfo info = javaMavenProject(files);

        files.add("Dockerfile");

        assertThat(info.detectedFiles()).containsExactly("pom.xml");
        assertThatThrownBy(() -> info.detectedFiles().add("x"))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void nullDetectedFilesBecomesEmptyList() {
        assertThat(javaMavenProject(null).detectedFiles()).isEmpty();
    }

    @Test
    void nullLanguageIsRejected() {
        assertThatThrownBy(() -> new ProjectInfo("p", null, BuildTool.MAVEN,
                null, null, null, false, false, List.of()))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("language");
    }
}
