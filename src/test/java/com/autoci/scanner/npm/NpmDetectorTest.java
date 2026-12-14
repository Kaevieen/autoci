package com.autoci.scanner.npm;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.autoci.model.BuildTool;
import com.autoci.model.Language;
import com.autoci.model.ProjectInfo;
import com.autoci.model.Stack;

class NpmDetectorTest {

    private final NpmDetector detector = new NpmDetector();

    @TempDir
    Path root;

    private ProjectInfo detect(String packageJson, String... extraFiles) throws IOException {
        Files.writeString(root.resolve("package.json"), packageJson);
        for (String file : extraFiles) {
            Files.writeString(root.resolve(file), "");
        }
        return detector.detect(root);
    }

    @Test
    void detectsATypicalReactProject() throws IOException {
        ProjectInfo info = detect("""
                {"name": "web", "scripts": {"test": "vitest run", "build": "vite build"},
                 "engines": {"node": ">=22"},
                 "dependencies": {"react": "^19.0.0"}, "devDependencies": {"vitest": "^3.0.0"}}
                """, "package-lock.json", "tsconfig.json");

        assertThat(info.language()).isEqualTo(Language.JAVASCRIPT);
        assertThat(info.buildTool()).isEqualTo(BuildTool.NPM);
        assertThat(info.stack()).isEqualTo(Stack.NODE_NPM);
        assertThat(info.framework()).isEqualTo("React");
        assertThat(info.testFramework()).isEqualTo("Vitest");
        assertThat(info.runtimeVersion()).isEqualTo("22");
        assertThat(info.hasTests()).isTrue();
        assertThat(info.detectedFiles()).containsExactly("package.json", "package-lock.json", "tsconfig.json");
    }

    @Test
    void npmInitPlaceholderIsNotATest() throws IOException {
        ProjectInfo info = detect("""
                {"scripts": {"test": "echo \\"Error: no test specified\\" && exit 1"}}
                """);

        assertThat(info.hasTests()).isFalse();
        assertThat(info.runtimeVersion()).isNull();
        assertThat(info.framework()).isNull();
    }

    @Test
    void nvmrcWinsOverEngines() throws IOException {
        Files.writeString(root.resolve(".nvmrc"), "v24.3.0\n");

        ProjectInfo info = detect("{\"engines\": {\"node\": \"^22\"}}");

        assertThat(info.runtimeVersion()).isEqualTo("24");
        assertThat(info.detectedFiles()).contains(".nvmrc");
    }

    @Test
    void yarnOrPnpmProjectsAreNotTreatedAsNpm() throws IOException {
        ProjectInfo info = detect("{\"scripts\": {\"test\": \"jest\"}}", "yarn.lock");

        assertThat(info.buildTool()).isEqualTo(BuildTool.UNKNOWN);
        assertThat(info.isSupported()).isFalse();
        assertThat(info.detectedFiles()).contains("yarn.lock");
    }

    @Test
    void brokenPackageJsonStillGivesANodeProject() throws IOException {
        ProjectInfo info = detect("{ not json");

        assertThat(info.stack()).isEqualTo(Stack.NODE_NPM);
        assertThat(info.hasTests()).isFalse();
    }

    @ParameterizedTest
    @CsvSource(nullValues = "null", value = {
            "22, 22", "v22.11.0, 22", "^22.1.0, 22", "~24, 24", "22.x, 22",
            ">=18, 22", ">= 18, 22", ">=22, 22", "'^20.19.0 || >=22.12.0', 22", "'^18 || ^20', 18", ">22, 24", ">=23, 24", "lts/*, null", "'', null"})
    void readsTheMajorVersion(String range, String expected) {
        assertThat(NpmDetector.fromRange(range)).isEqualTo(expected);
    }
}
