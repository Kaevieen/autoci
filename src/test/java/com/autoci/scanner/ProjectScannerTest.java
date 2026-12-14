package com.autoci.scanner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.autoci.model.BuildTool;
import com.autoci.model.Language;
import com.autoci.model.ProjectInfo;

class ProjectScannerTest {

    @TempDir
    Path projectDir;

    /** A simple test double: recognises any folder containing the given marker file. */
    private record FakeDetector(String markerFile, ProjectInfo result) implements ProjectDetector {
        @Override
        public boolean supports(Path root) {
            return Files.exists(root.resolve(markerFile));
        }

        @Override
        public ProjectInfo detect(Path root) {
            return result;
        }
    }

    private static ProjectInfo mavenResult() {
        return new ProjectInfo("p", Language.JAVA, BuildTool.MAVEN,
                null, null, null, false, false, List.of("pom.xml"));
    }

    @Test
    void usesTheDetectorThatRecognisesTheProject() throws IOException {
        Files.createFile(projectDir.resolve("pom.xml"));
        ProjectInfo expected = mavenResult();
        ProjectScanner scanner = new ProjectScanner(List.of(
                new FakeDetector("package.json", ProjectInfo.unknown("node")),
                new FakeDetector("pom.xml", expected)));

        assertThat(scanner.scan(projectDir)).isEqualTo(expected);
    }

    @Test
    void returnsUnknownWhenNoDetectorMatches() {
        ProjectScanner scanner = new ProjectScanner(List.of(
                new FakeDetector("pom.xml", mavenResult())));

        ProjectInfo info = scanner.scan(projectDir);

        assertThat(info.language()).isEqualTo(Language.UNKNOWN);
        assertThat(info.isSupported()).isFalse();
    }

    @Test
    void worksWithNoDetectorsAtAll() {
        assertThat(new ProjectScanner(List.of()).scan(projectDir).isSupported()).isFalse();
    }

    @Test
    void rejectsMissingDirectory() {
        ProjectScanner scanner = new ProjectScanner(List.of());

        assertThatThrownBy(() -> scanner.scan(projectDir.resolve("does-not-exist")))
                .isInstanceOf(InvalidProjectPathException.class)
                .hasMessageContaining("Not a directory");
    }

    @Test
    void rejectsAFileInsteadOfADirectory() throws IOException {
        Path file = Files.createFile(projectDir.resolve("pom.xml"));

        assertThatThrownBy(() -> new ProjectScanner(List.of()).scan(file))
                .isInstanceOf(InvalidProjectPathException.class);
    }

    @Test
    void rejectsNullPath() {
        assertThatThrownBy(() -> new ProjectScanner(List.of()).scan(null))
                .isInstanceOf(InvalidProjectPathException.class);
    }
}
