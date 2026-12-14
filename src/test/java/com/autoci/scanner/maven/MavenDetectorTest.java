package com.autoci.scanner.maven;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.autoci.model.BuildTool;
import com.autoci.model.Language;
import com.autoci.model.ProjectInfo;

class MavenDetectorTest {

    @TempDir
    Path root;

    private final MavenDetector detector = new MavenDetector(new PomReader());

    private static final String SPRING_BOOT_POM = """
            <project xmlns="http://maven.apache.org/POM/4.0.0">
              <parent>
                <groupId>org.springframework.boot</groupId>
                <artifactId>spring-boot-starter-parent</artifactId>
              </parent>
              <properties>
                <java.version>21</java.version>
              </properties>
              <dependencies>
                <dependency>
                  <groupId>org.springframework.boot</groupId>
                  <artifactId>spring-boot-starter-test</artifactId>
                </dependency>
              </dependencies>
            </project>
            """;

    private void write(String relativePath, String content) throws IOException {
        Path file = root.resolve(relativePath);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }

    @Test
    void supportsOnlyFoldersWithPomXml() throws IOException {
        assertThat(detector.supports(root)).isFalse();
        write("pom.xml", "<project/>");
        assertThat(detector.supports(root)).isTrue();
    }

    @Test
    void detectsFullSpringBootProject() throws IOException {
        write("pom.xml", SPRING_BOOT_POM);
        Files.createDirectories(root.resolve("src/main/java"));
        Files.createDirectories(root.resolve("src/test/java"));
        write("Dockerfile", "FROM eclipse-temurin:21");

        ProjectInfo info = detector.detect(root);

        assertThat(info.language()).isEqualTo(Language.JAVA);
        assertThat(info.buildTool()).isEqualTo(BuildTool.MAVEN);
        assertThat(info.framework()).isEqualTo("Spring Boot");
        assertThat(info.testFramework()).isEqualTo("JUnit");
        assertThat(info.runtimeVersion()).isEqualTo("21");
        assertThat(info.hasTests()).isTrue();
        assertThat(info.hasDocker()).isTrue();
        assertThat(info.isSupported()).isTrue();
        assertThat(info.detectedFiles())
                .containsExactly("pom.xml", "src/main/java", "src/test/java", "Dockerfile");
    }

    @Test
    void plainMavenProjectWithoutTestsOrDocker() throws IOException {
        write("pom.xml", "<project><properties><maven.compiler.release>17</maven.compiler.release></properties></project>");
        Files.createDirectories(root.resolve("src/main/java"));

        ProjectInfo info = detector.detect(root);

        assertThat(info.framework()).isNull();
        assertThat(info.testFramework()).isNull();
        assertThat(info.runtimeVersion()).isEqualTo("17");
        assertThat(info.hasTests()).isFalse();
        assertThat(info.hasDocker()).isFalse();
    }

    @Test
    void pomWithoutJavaSourcesIsNotJava() throws IOException {
        write("pom.xml", "<project/>");

        ProjectInfo info = detector.detect(root);

        assertThat(info.language()).isEqualTo(Language.UNKNOWN);
        assertThat(info.isSupported()).isFalse();
    }

    @Test
    void readsJavaVersionFromCompilerPluginAndResolvesProperties() throws IOException {
        write("pom.xml", """
                <project>
                  <properties><jdk>1.8</jdk></properties>
                  <build><plugins><plugin>
                    <artifactId>maven-compiler-plugin</artifactId>
                    <configuration><source>${jdk}</source></configuration>
                  </plugin></plugins></build>
                </project>
                """);

        assertThat(detector.detect(root).runtimeVersion()).isEqualTo("8");
    }

    @Test
    void malformedPomStillDetectsMavenButNoPomDetails() throws IOException {
        write("pom.xml", "<project><unclosed>");
        Files.createDirectories(root.resolve("src/main/java"));

        ProjectInfo info = detector.detect(root);

        assertThat(info.buildTool()).isEqualTo(BuildTool.MAVEN);
        assertThat(info.language()).isEqualTo(Language.JAVA);
        assertThat(info.runtimeVersion()).isNull();
        assertThat(info.framework()).isNull();
    }
}
