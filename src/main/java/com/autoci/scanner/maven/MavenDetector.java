package com.autoci.scanner.maven;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.autoci.model.BuildTool;
import com.autoci.model.Language;
import com.autoci.model.ProjectInfo;
import com.autoci.scanner.ProjectDetector;

/** Detects Maven projects: pom.xml marks the build tool, folders and pom contents fill in the rest. */
/** Runs first: a Java project with a package.json (e.g. for its web frontend) is still a Maven project. */
@Component
@Order(1)
public class MavenDetector implements ProjectDetector {

    private static final Logger log = LoggerFactory.getLogger(MavenDetector.class);

    static final String POM = "pom.xml";
    static final String MAIN_JAVA = "src/main/java";
    static final String TEST_JAVA = "src/test/java";
    static final String DOCKERFILE = "Dockerfile";

    private static final String SPRING_BOOT_GROUP = "org.springframework.boot";
    private static final List<String> JAVA_VERSION_PROPERTIES =
            List.of("maven.compiler.release", "java.version", "maven.compiler.source");

    private final PomReader pomReader;

    public MavenDetector(PomReader pomReader) {
        this.pomReader = pomReader;
    }

    @Override
    public boolean supports(Path projectRoot) {
        return Files.isRegularFile(projectRoot.resolve(POM));
    }

    @Override
    public ProjectInfo detect(Path projectRoot) {
        boolean hasJavaSources = Files.isDirectory(projectRoot.resolve(MAIN_JAVA));
        boolean hasTests = Files.isDirectory(projectRoot.resolve(TEST_JAVA));
        boolean hasDocker = Files.isRegularFile(projectRoot.resolve(DOCKERFILE));
        PomFile pom = readPomSafely(projectRoot.resolve(POM));

        return new ProjectInfo(
                projectRoot.toString(),
                hasJavaSources ? Language.JAVA : Language.UNKNOWN,
                BuildTool.MAVEN,
                pom == null ? null : detectFramework(pom),
                pom == null ? null : detectTestFramework(pom),
                pom == null ? null : detectJavaVersion(pom),
                hasTests,
                hasDocker,
                detectedFiles(hasJavaSources, hasTests, hasDocker));
    }

    /** A broken pom.xml should not crash the scan: we still know it's a Maven project. */
    private PomFile readPomSafely(Path pomPath) {
        try {
            return pomReader.read(pomPath);
        } catch (PomParseException e) {
            log.warn("{}: pom-based detection skipped", e.getMessage());
            return null;
        }
    }

    static String detectFramework(PomFile pom) {
        boolean springBoot = SPRING_BOOT_GROUP.equals(pom.parentGroupId())
                || pom.dependencies().stream().anyMatch(d -> SPRING_BOOT_GROUP.equals(d.groupId()));
        return springBoot ? "Spring Boot" : null;
    }

    static String detectTestFramework(PomFile pom) {
        boolean junit = pom.dependencies().stream().anyMatch(d ->
                "org.junit.jupiter".equals(d.groupId())
                        || "junit".equals(d.groupId())
                        || isSpringBootTestStarter(d));
        return junit ? "JUnit" : null;
    }

    /** spring-boot-starter-test and e.g. spring-boot-starter-webmvc-test all bundle JUnit. */
    private static boolean isSpringBootTestStarter(MavenDependency d) {
        return SPRING_BOOT_GROUP.equals(d.groupId())
                && d.artifactId() != null
                && d.artifactId().startsWith("spring-boot-starter")
                && d.artifactId().endsWith("-test");
    }

    static String detectJavaVersion(PomFile pom) {
        Stream<String> candidates = Stream.concat(
                Stream.ofNullable(pom.compilerRelease()),
                JAVA_VERSION_PROPERTIES.stream().map(key -> pom.properties().get(key)));
        return candidates
                .map(value -> resolveProperty(value, pom))
                .map(MavenDetector::normalizeJavaVersion)
                .filter(v -> v != null && v.matches("\\d+"))
                .findFirst()
                .orElse(null);
    }

    /** Turns "${java.version}" into the property's value (one level deep). */
    private static String resolveProperty(String value, PomFile pom) {
        if (value != null && value.startsWith("${") && value.endsWith("}")) {
            return pom.properties().get(value.substring(2, value.length() - 1));
        }
        return value;
    }

    /** "1.8" → "8"; "17" stays "17". */
    private static String normalizeJavaVersion(String version) {
        if (version == null) {
            return null;
        }
        return version.startsWith("1.") ? version.substring(2) : version;
    }

    private static List<String> detectedFiles(boolean java, boolean tests, boolean docker) {
        List<String> files = new ArrayList<>(List.of(POM));
        if (java) {
            files.add(MAIN_JAVA);
        }
        if (tests) {
            files.add(TEST_JAVA);
        }
        if (docker) {
            files.add(DOCKERFILE);
        }
        return files;
    }
}
