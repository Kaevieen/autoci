package com.autoci.rules;

import java.util.List;
import java.util.regex.Pattern;

/**
 * What AutoCI allows in a CI configuration. Shared by the Rules Engine (before
 * generating) and the validator (after generating), so the two can never disagree.
 */
public final class CIPolicy {

    private CIPolicy() {
    }

    /** Java LTS releases available from Temurin. */
    public static final List<String> SUPPORTED_JAVA_VERSIONS = List.of("8", "11", "17", "21", "25");

    static final int MAX_COMMAND_LENGTH = 200;

    /**
     * Maven or the Maven wrapper with plain arguments only. Characters such as
     * {@code ; | & $ `} and line breaks are not allowed, so no second command can be chained on.
     */
    private static final Pattern MAVEN_COMMAND = Pattern.compile("(mvn|\\./mvnw)( [-A-Za-z0-9.=:_,/]+)*");

    public static boolean isSupportedJavaVersion(String version) {
        return SUPPORTED_JAVA_VERSIONS.contains(version);
    }

    /** For workflows people wrote themselves: mvn or ./mvnw. */
    public static boolean isAllowedCommand(String command) {
        return command != null
                && command.length() <= MAX_COMMAND_LENGTH
                && MAVEN_COMMAND.matcher(command).matches();
    }

    /**
     * For workflows AutoCI generates: plain mvn only. The scanner does not check
     * whether a project includes the Maven wrapper, so ./mvnw could fail in CI.
     */
    public static boolean isGeneratableCommand(String command) {
        return isAllowedCommand(command) && (command.equals("mvn") || command.startsWith("mvn "));
    }
}
