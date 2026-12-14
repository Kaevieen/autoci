package com.autoci.logs;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import com.autoci.security.SecretRedactor;

/**
 * Reads a GitHub Actions log (Maven or npm builds) and reports what failed. Pure rules, no AI:
 * the same log always gives the same report.
 */
@Component
public class FailureLogParser {

    static final int MAX_ERRORS = 20;
    static final int MAX_TESTS = 20;
    static final int MAX_LINE_CHARS = 500;
    private static final int EXCERPT_BEFORE = 5;
    private static final int EXCERPT_AFTER = 25;

    private static final Pattern ANSI = Pattern.compile("\u001B\\[[0-9;]*[A-Za-z]");
    private static final Pattern TIMESTAMP = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}T[0-9:.]+Z ?");
    private static final String GROUP = "##[group]Run ";
    private static final String GH_ERROR = "##[error]";
    private static final String MVN_ERROR = "[ERROR]";
    private static final Pattern NPM_ERROR = Pattern.compile("^npm (ERR!|error)\\s?");

    /** Maven noise that says nothing about the cause. */
    private static final List<String> BOILERPLATE = List.of(
            "-> [Help", "Re-run Maven using", "For more information about the errors", "To see the full stack trace",
            "[Help 1]", "After correcting the problems", "mvn <args> -rf");

    /** Checked in this order: the first category with a matching line wins. */
    private static final Map<FailureCategory, Pattern> CATEGORY_PATTERNS = orderedPatterns();

    /** "[ERROR] com.x.FooTest.bar -- Time elapsed: 0.01 s <<< FAILURE!" (Surefire 3) */
    private static final Pattern SUREFIRE_FAILURE =
            Pattern.compile("^\\[ERROR\\] (?:[\\w$]+\\.)*([\\w$]+)\\.([\\w$]+)(?:\\(.*\\))? -- Time elapsed.*<<< (FAILURE|ERROR)!");
    /** "[ERROR]   FooTest.bar:42 expected..." (the summary at the end of the tests) */
    private static final Pattern SUREFIRE_SUMMARY =
            Pattern.compile("^\\[ERROR\\]\\s{2,}([A-Z][\\w$]*)\\.([\\w$]+)(?::\\d+)?(?:\\s|$)");

    /** Jest: "  ● Calculator › adds numbers" */
    private static final Pattern JEST_FAILURE = Pattern.compile("^\\s*● (.+ › .+)$");
    /** Vitest: " FAIL  src/calc.test.ts > Calculator > adds numbers" */
    private static final Pattern VITEST_FAILURE = Pattern.compile("^\\s*(?:×|FAIL)\\s+\\S+\\.(?:test|spec)\\.[cm]?[jt]sx?\\s+>\\s+(.+)$");

    private final SecretRedactor redactor;

    public FailureLogParser(SecretRedactor redactor) {
        this.redactor = redactor;
    }

    public FailureReport parse(String rawLog, boolean truncated) {
        List<String> lines = clean(redactor.redact(rawLog == null ? "" : rawLog));

        String currentStep = null;
        String failedStep = null;
        int firstError = -1;
        Set<String> errors = new LinkedHashSet<>();
        Set<String> tests = new LinkedHashSet<>();

        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.startsWith(GROUP)) {
                currentStep = line.substring(GROUP.length()).strip();
            }
            failedTest(line).filter(t -> tests.size() < MAX_TESTS).ifPresent(tests::add);
            String error = errorText(line);
            if (error == null) {
                continue;
            }
            if (firstError < 0) {
                firstError = i;
            }
            if (line.startsWith(GH_ERROR) && failedStep == null) {
                failedStep = currentStep;
            }
            if (!error.isEmpty() && errors.size() < MAX_ERRORS) {
                errors.add(error);
            }
        }

        FailureCategory category = categorize(lines, firstError >= 0);
        return new FailureReport(category, category.title(), category.hint(), failedStep,
                List.copyOf(errors), List.copyOf(tests), excerpt(lines, firstError), truncated);
    }

    /** Strips colors and timestamps, and shortens very long lines. */
    static List<String> clean(String log) {
        List<String> lines = new ArrayList<>();
        for (String line : log.split("\\r?\\n")) {
            String cleaned = TIMESTAMP.matcher(ANSI.matcher(line).replaceAll("")).replaceFirst("").stripTrailing();
            if (cleaned.startsWith("﻿")) {
                cleaned = cleaned.substring(1);
            }
            lines.add(cleaned.length() > MAX_LINE_CHARS ? cleaned.substring(0, MAX_LINE_CHARS) + "…" : cleaned);
        }
        return lines;
    }

    /** The message of an error line, "" for an error line without useful text, null for other lines. */
    private static String errorText(String line) {
        String text;
        if (line.startsWith(GH_ERROR)) {
            text = line.substring(GH_ERROR.length());
        } else if (line.startsWith(MVN_ERROR)) {
            text = line.substring(MVN_ERROR.length());
        } else if (NPM_ERROR.matcher(line).find()) {
            text = NPM_ERROR.matcher(line).replaceFirst("");
        } else {
            return null;
        }
        text = text.strip();
        return BOILERPLATE.stream().anyMatch(text::contains) ? "" : text;
    }

    private static Optional<String> failedTest(String line) {
        for (Pattern pattern : List.of(SUREFIRE_FAILURE, SUREFIRE_SUMMARY)) {
            Matcher m = pattern.matcher(line);
            if (m.find() && !m.group(1).equals("Tests")) {
                return Optional.of(m.group(1) + "." + m.group(2));
            }
        }
        for (Pattern pattern : List.of(JEST_FAILURE, VITEST_FAILURE)) {
            Matcher m = pattern.matcher(line);
            if (m.find()) {
                return Optional.of(m.group(1).strip());
            }
        }
        return Optional.empty();
    }

    private static FailureCategory categorize(List<String> lines, boolean hasErrors) {
        for (Map.Entry<FailureCategory, Pattern> entry : CATEGORY_PATTERNS.entrySet()) {
            for (String line : lines) {
                if (entry.getValue().matcher(line).find()) {
                    return entry.getKey();
                }
            }
        }
        return hasErrors ? FailureCategory.UNKNOWN : FailureCategory.NO_FAILURE_FOUND;
    }

    private static List<String> excerpt(List<String> lines, int firstError) {
        if (firstError < 0) {
            return List.of();
        }
        int from = Math.max(0, firstError - EXCERPT_BEFORE);
        int to = Math.min(lines.size(), firstError + EXCERPT_AFTER);
        return List.copyOf(lines.subList(from, to));
    }

    private static Map<FailureCategory, Pattern> orderedPatterns() {
        // Order matters: a wrong Java version also shows up as a compilation error,
        // and a missing dependency stops the build before compiling.
        var map = new LinkedHashMap<FailureCategory, Pattern>();
        map.put(FailureCategory.VERSION_MISMATCH, Pattern.compile(
                "invalid target release|release version \\d+ not supported|UnsupportedClassVersionError"
                        + "|class file has wrong version|compiled by a more recent version of the Java Runtime"
                        + "|Unsupported class file major version"
                        + "|The engine \"node\" is incompatible|Unsupported engine|EBADENGINE"));
        map.put(FailureCategory.DEPENDENCY_RESOLUTION, Pattern.compile(
                "Could not resolve dependencies|Could not find artifact|Failed to read artifact descriptor"
                        + "|Could not transfer artifact|Non-resolvable parent POM|PluginResolutionException"
                        + "|code (ERESOLVE|E404|ETARGET|EINTEGRITY)|package\\.json and package-lock\\.json"
                        + "|Cannot find module|Module not found"));
        map.put(FailureCategory.COMPILATION_ERROR, Pattern.compile(
                "COMPILATION ERROR|Compilation failure|cannot find symbol|\\.java:\\[\\d+,\\d+\\]|error TS\\d+:"));
        map.put(FailureCategory.OUT_OF_MEMORY, Pattern.compile("java\\.lang\\.OutOfMemoryError|Java heap space|JavaScript heap out of memory"));
        map.put(FailureCategory.TEST_FAILURE, Pattern.compile(
                "There are test failures|<<< (FAILURE|ERROR)!|Tests run: \\d+, Failures: [1-9]|Tests run: \\d+, Failures: \\d+, Errors: [1-9]"
                        + "|Tests:\\s+\\d+ failed|Test Files\\s+\\d+ failed|^\\s*\\d+ failing"));
        map.put(FailureCategory.TIMEOUT, Pattern.compile(
                "exceeded the maximum execution time|The operation was canceled"));
        map.put(FailureCategory.PERMISSION_DENIED, Pattern.compile("Permission denied"));
        map.put(FailureCategory.COMMAND_NOT_FOUND, Pattern.compile("command not found|: not found$"));
        return Collections.unmodifiableMap(map);
    }
}
