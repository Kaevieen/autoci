package com.autoci.model;

import java.util.List;
import java.util.Objects;

/**
 * The facts AutoCI detected about a project.
 *
 * <p>Built only by deterministic code (the scanner), never by the AI.
 * It is immutable: once created, it cannot change.
 *
 * @param projectPath   the folder that was scanned
 * @param language      main language, or UNKNOWN
 * @param buildTool     build tool, or UNKNOWN
 * @param framework     e.g. "Spring Boot"; null if none was detected
 * @param testFramework e.g. "JUnit"; null if none was detected
 * @param runtimeVersion e.g. "21" for Java, "22" for Node.js; null if the build file declares none
 * @param hasTests      true if a test source folder exists
 * @param hasDocker     true if a Dockerfile exists
 * @param detectedFiles the marker files that led to these conclusions
 */
public record ProjectInfo(
        String projectPath,
        Language language,
        BuildTool buildTool,
        String framework,
        String testFramework,
        String runtimeVersion,
        boolean hasTests,
        boolean hasDocker,
        List<String> detectedFiles) {

    public ProjectInfo {
        Objects.requireNonNull(projectPath, "projectPath must not be null");
        Objects.requireNonNull(language, "language must not be null (use UNKNOWN)");
        Objects.requireNonNull(buildTool, "buildTool must not be null (use UNKNOWN)");
        detectedFiles = detectedFiles == null ? List.of() : List.copyOf(detectedFiles);
    }

    /** A result for a folder where nothing could be detected. */
    public static ProjectInfo unknown(String projectPath) {
        return new ProjectInfo(projectPath, Language.UNKNOWN, BuildTool.UNKNOWN,
                null, null, null, false, false, List.of());
    }

    /** The language + build tool combination AutoCI can generate CI for, or null. */
    public Stack stack() {
        return Stack.of(language, buildTool).orElse(null);
    }

    /** True when AutoCI can generate CI for this project. */
    public boolean isSupported() {
        return stack() != null;
    }
}
