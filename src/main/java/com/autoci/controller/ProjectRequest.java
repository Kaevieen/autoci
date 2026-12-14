package com.autoci.controller;

import java.nio.file.Path;

import com.autoci.scanner.InvalidProjectPathException;

/** Request body naming a project folder on the machine running AutoCI. */
public record ProjectRequest(String projectPath) {

    /**
     * The folder as a Path. A blank value is rejected here because
     * {@code Path.of("")} would silently mean "the server's own folder".
     */
    public Path toPath() {
        if (projectPath == null || projectPath.isBlank()) {
            throw new InvalidProjectPathException("projectPath is required");
        }
        return Path.of(projectPath.strip());
    }
}
