package com.autoci.logs;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import com.autoci.security.SecretRedactor;

class FailureLogParserTest {

    private final FailureLogParser parser = new FailureLogParser(new SecretRedactor());

    private static String resource(String name) throws IOException {
        try (InputStream in = FailureLogParserTest.class.getResourceAsStream("/logs/" + name)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private FailureReport parse(String log) {
        return parser.parse(log, false);
    }

    @Test
    void readsARealisticTestFailure() throws IOException {
        FailureReport report = parse(resource("test-failure.log"));

        assertThat(report.category()).isEqualTo(FailureCategory.TEST_FAILURE);
        assertThat(report.title()).isEqualTo("Tests failed");
        assertThat(report.failedStep()).isEqualTo("mvn -B test");
        assertThat(report.failedTests()).containsExactly("CalculatorTest.addsNumbers");
        assertThat(report.errorLines())
                .contains("Process completed with exit code 1.")
                .anyMatch(line -> line.contains("There are test failures"))
                .noneMatch(line -> line.contains("Help 1") || line.contains("Re-run Maven"));
        assertThat(report.truncated()).isFalse();
    }

    @Test
    void removesTimestampsAndColors() throws IOException {
        FailureReport report = parse(resource("test-failure.log"));

        assertThat(report.excerpt()).allSatisfy(line -> {
            assertThat(line).doesNotContain("\u001B").doesNotStartWith("2026-12-14T");
        });
    }

    @Test
    void neverReturnsSecretsFromTheLog() throws IOException {
        String log = resource("test-failure.log")
                + "[ERROR] git push https://bot:ghp_abcdefghijklmnopqrstuvwxyz0123456789@github.com/o/r failed\n";

        FailureReport report = parse(log);

        assertThat(String.join("\n", report.excerpt()) + report.errorLines())
                .doesNotContain("hunter2hunter2")
                .doesNotContain("ghp_abcdefghijklmnopqrstuvwxyz0123456789");
    }

    @Test
    void javaVersionMismatchWinsOverCompilationError() {
        FailureReport report = parse("""
                [ERROR] COMPILATION ERROR :
                [ERROR] Failed to execute goal org.apache.maven.plugins:maven-compiler-plugin:3.14.0:compile: Fatal error compiling: error: invalid target release: 25
                ##[error]Process completed with exit code 1.
                """);

        assertThat(report.category()).isEqualTo(FailureCategory.VERSION_MISMATCH);
    }

    @Test
    void compilationError() {
        FailureReport report = parse("""
                ##[group]Run mvn -B package -DskipTests
                ##[endgroup]
                [ERROR] COMPILATION ERROR :
                [ERROR] /home/runner/work/app/src/main/java/App.java:[12,9] cannot find symbol
                ##[error]Process completed with exit code 1.
                """);

        assertThat(report.category()).isEqualTo(FailureCategory.COMPILATION_ERROR);
        assertThat(report.failedStep()).isEqualTo("mvn -B package -DskipTests");
        assertThat(report.errorLines()).contains("/home/runner/work/app/src/main/java/App.java:[12,9] cannot find symbol");
        assertThat(report.failedTests()).isEmpty();
    }

    @Test
    void dependencyResolution() {
        assertThat(parse("[ERROR] Failed to execute goal on project app: Could not resolve dependencies for project x:app:jar:1.0\n")
                .category()).isEqualTo(FailureCategory.DEPENDENCY_RESOLUTION);
    }

    @Test
    void permissionDeniedOnWrapper() {
        assertThat(parse("/home/runner/work/_temp/x.sh: line 1: ./mvnw: Permission denied\n##[error]Process completed with exit code 126.\n")
                .category()).isEqualTo(FailureCategory.PERMISSION_DENIED);
    }

    @Test
    void unrecognizedErrorIsUnknown() {
        FailureReport report = parse("something odd\n##[error]Process completed with exit code 3.\n");

        assertThat(report.category()).isEqualTo(FailureCategory.UNKNOWN);
        assertThat(report.excerpt()).containsExactly("something odd", "##[error]Process completed with exit code 3.");
    }

    @Test
    void successfulLogHasNoFailure() {
        FailureReport report = parse("[INFO] BUILD SUCCESS\n");

        assertThat(report.category()).isEqualTo(FailureCategory.NO_FAILURE_FOUND);
        assertThat(report.excerpt()).isEmpty();
        assertThat(report.failedStep()).isNull();
    }

    @Test
    void limitsErrorsAndShortensLongLines() {
        StringBuilder log = new StringBuilder();
        for (int i = 0; i < 100; i++) {
            log.append("[ERROR] problem ").append(i).append('\n');
        }
        log.append("[ERROR] ").append("x".repeat(5000)).append('\n');

        FailureReport report = parse(log.toString());

        assertThat(report.errorLines()).hasSize(FailureLogParser.MAX_ERRORS);
        assertThat(FailureLogParser.clean("y".repeat(5000)).getFirst()).hasSize(FailureLogParser.MAX_LINE_CHARS + 1);
    }

    @Test
    void handlesEmptyAndNullLogs() {
        assertThat(parse("").category()).isEqualTo(FailureCategory.NO_FAILURE_FOUND);
        assertThat(parse(null).category()).isEqualTo(FailureCategory.NO_FAILURE_FOUND);
    }

    // --- Node.js / npm ---

    @Test
    void jestFailure() {
        FailureReport report = parse("""
                ##[group]Run npm test
                ##[endgroup]
                FAIL src/calc.test.js
                  ● Calculator › adds numbers
                    expect(received).toBe(expected)
                Tests:       1 failed, 4 passed, 5 total
                ##[error]Process completed with exit code 1.
                """);

        assertThat(report.category()).isEqualTo(FailureCategory.TEST_FAILURE);
        assertThat(report.failedStep()).isEqualTo("npm test");
        assertThat(report.failedTests()).containsExactly("Calculator › adds numbers");
    }

    @Test
    void vitestFailure() {
        FailureReport report = parse("""
                 FAIL  src/calc.test.ts > Calculator > adds numbers
                 Test Files  1 failed (1)
                ##[error]Process completed with exit code 1.
                """);

        assertThat(report.category()).isEqualTo(FailureCategory.TEST_FAILURE);
        assertThat(report.failedTests()).containsExactly("Calculator > adds numbers");
    }

    @Test
    void outOfSyncLockFileIsADependencyProblem() {
        FailureReport report = parse("""
                npm error code EUSAGE
                npm error `npm ci` can only install packages when your package.json and package-lock.json are in sync.
                ##[error]Process completed with exit code 1.
                """);

        assertThat(report.category()).isEqualTo(FailureCategory.DEPENDENCY_RESOLUTION);
        assertThat(report.errorLines()).contains("code EUSAGE");
    }

    @Test
    void typeScriptErrorIsACompilationError() {
        assertThat(parse("src/app.ts(3,7): error TS2322: Type 'string' is not assignable to type 'number'.\n"
                + "##[error]Process completed with exit code 2.\n").category())
                .isEqualTo(FailureCategory.COMPILATION_ERROR);
    }

    @Test
    void wrongNodeVersionIsAVersionMismatch() {
        assertThat(parse("npm warn EBADENGINE Unsupported engine { required: { node: '>=24' } }\n"
                + "##[error]Process completed with exit code 1.\n").category())
                .isEqualTo(FailureCategory.VERSION_MISMATCH);
    }
}
