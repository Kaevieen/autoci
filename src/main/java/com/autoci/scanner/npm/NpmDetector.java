package com.autoci.scanner.npm;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Arrays;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.autoci.model.BuildTool;
import com.autoci.model.Language;
import com.autoci.model.ProjectInfo;
import com.autoci.rules.CIPolicy;
import com.autoci.scanner.ProjectDetector;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** Recognises Node.js projects built with npm, from package.json and the files next to it. */
@Component
@Order(2)
public class NpmDetector implements ProjectDetector {

    private static final Logger log = LoggerFactory.getLogger(NpmDetector.class);

    public static final String PACKAGE_JSON = "package.json";
    public static final List<String> VERSION_FILES = List.of(".nvmrc", ".node-version");
    static final String LOCK_FILE = "package-lock.json";
    /** Projects locked by another package manager: npm would ignore or break their lock. */
    static final List<String> OTHER_LOCK_FILES = List.of("yarn.lock", "pnpm-lock.yaml", "bun.lockb", "bun.lock");
    static final long MAX_BYTES = 1_000_000;

    /** What "npm init" puts in scripts.test: it fails on purpose, so it is not a real test. */
    private static final String NPM_PLACEHOLDER_TEST = "no test specified";

    /** Checked in order: the first dependency found names the framework. */
    private static final Map<String, String> FRAMEWORKS = ordered(
            "next", "Next.js", "@nestjs/core", "NestJS", "@angular/core", "Angular", "nuxt", "Nuxt",
            "vue", "Vue", "react", "React", "express", "Express");
    private static final Map<String, String> TEST_FRAMEWORKS = ordered(
            "vitest", "Vitest", "jest", "Jest", "mocha", "Mocha", "@playwright/test", "Playwright");

    private static final Pattern MAJOR = Pattern.compile("(\\d+)");

    @JsonIgnoreProperties(ignoreUnknown = true)
    record PackageJson(Map<String, Object> scripts, Map<String, Object> engines,
            Map<String, Object> dependencies, Map<String, Object> devDependencies) {

        static final PackageJson EMPTY = new PackageJson(Map.of(), Map.of(), Map.of(), Map.of());

        PackageJson {
            scripts = scripts == null ? Map.of() : scripts;
            engines = engines == null ? Map.of() : engines;
            dependencies = dependencies == null ? Map.of() : dependencies;
            devDependencies = devDependencies == null ? Map.of() : devDependencies;
        }

        boolean dependsOn(String name) {
            return dependencies.containsKey(name) || devDependencies.containsKey(name);
        }
    }

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @Override
    public boolean supports(Path projectRoot) {
        return Files.isRegularFile(projectRoot.resolve(PACKAGE_JSON));
    }

    @Override
    public ProjectInfo detect(Path projectRoot) {
        PackageJson pkg = read(projectRoot.resolve(PACKAGE_JSON));
        List<String> files = new ArrayList<>(List.of(PACKAGE_JSON));
        boolean otherManager = false;
        for (String name : List.of(LOCK_FILE, ".nvmrc", ".node-version", "tsconfig.json", "Dockerfile")) {
            if (Files.isRegularFile(projectRoot.resolve(name))) {
                files.add(name);
            }
        }
        for (String name : OTHER_LOCK_FILES) {
            if (Files.isRegularFile(projectRoot.resolve(name))) {
                files.add(name);
                otherManager = true;
            }
        }
        return new ProjectInfo(
                projectRoot.toString(),
                Language.JAVASCRIPT,
                otherManager ? BuildTool.UNKNOWN : BuildTool.NPM,
                firstDependency(pkg, FRAMEWORKS),
                firstDependency(pkg, TEST_FRAMEWORKS),
                nodeVersion(projectRoot, pkg),
                hasTestScript(pkg),
                files.contains("Dockerfile"),
                files);
    }

    private PackageJson read(Path file) {
        try {
            if (Files.size(file) > MAX_BYTES) {
                log.warn("package.json is larger than 1 MB: detection skipped");
                return PackageJson.EMPTY;
            }
            PackageJson pkg = jsonMapper.readValue(Files.readString(file, StandardCharsets.UTF_8), PackageJson.class);
            return pkg == null ? PackageJson.EMPTY : pkg;
        } catch (IOException | JacksonException e) {
            log.warn("package.json could not be read: detection skipped");
            return PackageJson.EMPTY;
        }
    }

    static boolean hasTestScript(PackageJson pkg) {
        Object test = pkg.scripts().get("test");
        return test instanceof String s && !s.isBlank() && !s.contains(NPM_PLACEHOLDER_TEST);
    }

    private static String firstDependency(PackageJson pkg, Map<String, String> candidates) {
        return candidates.entrySet().stream()
                .filter(e -> pkg.dependsOn(e.getKey()))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse(null);
    }

    /** The major Node.js version: .nvmrc / .node-version first, then "engines.node". */
    private static String nodeVersion(Path root, PackageJson pkg) {
        for (String name : VERSION_FILES) {
            Path file = root.resolve(name);
            try {
                if (Files.isRegularFile(file) && Files.size(file) < 1000) {
                    Optional<String> major = major(Files.readString(file, StandardCharsets.UTF_8).strip());
                    if (major.isPresent()) {
                        return major.get();
                    }
                }
            } catch (IOException e) {
                log.warn("{} could not be read", name);
            }
        }
        return pkg.engines().get("node") instanceof String range ? fromRange(range) : null;
    }

    /**
     * "22", "v22.11.0", "^22.1", "~22", "22.x" give 22. A lower bound such as ">=18"
     * gives the oldest supported LTS that satisfies it (22), since that is what the
     * project promises to work on. Aliases such as "lts/*" give null (no opinion).
     * With alternatives (a || b), the first one that is still supported wins.
     */
    static String fromRange(String range) {
        // "^20.19.0 || >=22.12.0": take the first alternative that is still supported.
        List<String> majors = Arrays.stream(range.split("\\|\\|"))
                .map(NpmDetector::fromSingleRange)
                .filter(Objects::nonNull)
                .toList();
        return majors.stream().filter(CIPolicy::isSupportedNodeVersion).findFirst()
                .orElse(majors.isEmpty() ? null : majors.getFirst());
    }

    private static String fromSingleRange(String range) {
        String value = range.strip();
        Optional<String> major = major(value);
        if (major.isEmpty()) {
            return null;
        }
        if (value.startsWith(">")) {
            int min = Integer.parseInt(major.get()) + (value.startsWith(">=") ? 0 : 1);
            return CIPolicy.SUPPORTED_NODE_VERSIONS.stream()
                    .filter(v -> Integer.parseInt(v) >= min)
                    .findFirst()
                    .orElse(major.get());
        }
        return major.get();
    }

    private static Optional<String> major(String value) {
        if (value.startsWith("lts") || value.equals("node")) {
            return Optional.empty();
        }
        Matcher m = MAJOR.matcher(value);
        return m.find() ? Optional.of(m.group(1)) : Optional.empty();
    }

    private static Map<String, String> ordered(String... pairs) {
        Map<String, String> map = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            map.put(pairs[i], pairs[i + 1]);
        }
        return map;
    }
}
