package com.autoci.scanner;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.autoci.model.BuildTool;
import com.autoci.model.Language;
import com.autoci.model.ProjectInfo;
import com.autoci.model.Stack;

/** Wires the real Spring beans together and scans AutoCI's own source folder. */
@SpringBootTest
class ProjectScannerIntegrationTest {

    @Autowired
    private ProjectScanner scanner;

    @Test
    void scansAutoCiItself() {
        // Maven runs tests from the project root, so "" is the autoci folder.
        ProjectInfo info = scanner.scan(Path.of(""));

        assertThat(info.language()).isEqualTo(Language.JAVA);
        assertThat(info.buildTool()).isEqualTo(BuildTool.MAVEN);
        assertThat(info.framework()).isEqualTo("Spring Boot");
        assertThat(info.testFramework()).isEqualTo("JUnit");
        assertThat(info.runtimeVersion()).isEqualTo("21");
        assertThat(info.hasTests()).isTrue();
        assertThat(info.hasDocker()).isFalse();
    }

    @Test
    void mavenWinsWhenAJavaProjectAlsoHasAPackageJson(@TempDir Path root) throws IOException {
        Files.writeString(root.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion></project>");
        Files.writeString(root.resolve("package.json"), "{\"scripts\": {\"build\": \"vite build\"}}");
        Files.createDirectories(root.resolve("src/main/java"));

        assertThat(scanner.scan(root).stack()).isEqualTo(Stack.JAVA_MAVEN);
    }

    @Test
    void recognisesANodeProject(@TempDir Path root) throws IOException {
        Files.writeString(root.resolve("package.json"), "{\"scripts\": {\"test\": \"jest\"}}");

        ProjectInfo info = scanner.scan(root);

        assertThat(info.stack()).isEqualTo(Stack.NODE_NPM);
        assertThat(info.hasTests()).isTrue();
    }
}
