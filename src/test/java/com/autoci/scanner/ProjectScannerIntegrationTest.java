package com.autoci.scanner;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.autoci.model.BuildTool;
import com.autoci.model.Language;
import com.autoci.model.ProjectInfo;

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
        assertThat(info.javaVersion()).isEqualTo("21");
        assertThat(info.hasTests()).isTrue();
        assertThat(info.hasDocker()).isFalse();
    }
}
