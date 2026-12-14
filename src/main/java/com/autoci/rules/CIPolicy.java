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

    /** Node.js LTS lines still maintained (20 reached end of life in April 2026). */
    public static final List<String> SUPPORTED_NODE_VERSIONS = List.of("22", "24", "26");

    static final int MAX_COMMAND_LENGTH = 200;

    /*
     * One build-tool command with plain arguments. Characters such as ; | & $ `
     * and line breaks are not allowed, so no second command can be chained on.
     */
    private static final Pattern MAVEN_COMMAND = Pattern.compile("(mvn|\\./mvnw)( [-A-Za-z0-9.=:_,/]+)*");
    private static final Pattern NPM_COMMAND =
            Pattern.compile("npm (ci|install|test|run [a-z0-9][a-z0-9:._-]*)( (--|--?[a-z][a-z0-9-]*(=[A-Za-z0-9._-]+)?))*");

    public static boolean isSupportedJavaVersion(String version) {
        return SUPPORTED_JAVA_VERSIONS.contains(version);
    }

    public static boolean isSupportedNodeVersion(String version) {
        return SUPPORTED_NODE_VERSIONS.contains(version);
    }

    public static boolean isMavenCommand(String command) {
        return fits(command) && MAVEN_COMMAND.matcher(command).matches();
    }

    public static boolean isNpmCommand(String command) {
        return fits(command) && NPM_COMMAND.matcher(command).matches();
    }

    /** For workflows people wrote themselves: any supported build tool's command. */
    public static boolean isAllowedCommand(String command) {
        return isMavenCommand(command) || isNpmCommand(command);
    }

    private static boolean fits(String command) {
        return command != null && command.length() <= MAX_COMMAND_LENGTH;
    }
}
