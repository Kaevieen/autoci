package com.autoci.model;

import java.util.Arrays;
import java.util.Optional;

/** A language + build tool combination AutoCI can generate CI for. */
public enum Stack {
    JAVA_MAVEN(Language.JAVA, BuildTool.MAVEN),
    NODE_NPM(Language.JAVASCRIPT, BuildTool.NPM);

    private final Language language;
    private final BuildTool buildTool;

    Stack(Language language, BuildTool buildTool) {
        this.language = language;
        this.buildTool = buildTool;
    }

    public static Optional<Stack> of(Language language, BuildTool buildTool) {
        return Arrays.stream(values())
                .filter(s -> s.language == language && s.buildTool == buildTool)
                .findFirst();
    }
}
