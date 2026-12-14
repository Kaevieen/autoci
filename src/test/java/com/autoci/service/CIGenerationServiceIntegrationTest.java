package com.autoci.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;

/** Creates a small Java/Maven project on disk and generates its ci.yml with the real beans. */
@SpringBootTest
class CIGenerationServiceIntegrationTest {

    private static final String POM = """
            <project>
              <modelVersion>4.0.0</modelVersion>
              <groupId>demo</groupId>
              <artifactId>demo</artifactId>
              <version>1.0</version>
              <properties>
                <maven.compiler.release>21</maven.compiler.release>
              </properties>
            </project>
            """;

    @Autowired
    private CIGenerationService service;

    @TempDir
    Path project;

    private void createJavaMavenProject() throws IOException {
        Files.writeString(project.resolve("pom.xml"), POM);
        Files.createDirectories(project.resolve("src/main/java"));
        Files.createDirectories(project.resolve("src/test/java"));
    }

    @Test
    void writesTheExpectedCiYml() throws IOException {
        createJavaMavenProject();

        Path written = service.generateAndWrite(project);

        String expected = new ClassPathResource("expected/java-maven-full.yml")
                .getContentAsString(StandardCharsets.UTF_8);
        assertThat(written).isEqualTo(project.resolve(".github/workflows/ci.yml"));
        assertThat(Files.readString(written)).isEqualTo(expected);
    }

    @Test
    void rejectsFolderThatIsNotAJavaMavenProject() {
        assertThatThrownBy(() -> service.generate(project))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
