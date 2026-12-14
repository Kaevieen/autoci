package com.autoci.service;

import java.nio.file.Path;

import com.autoci.github.RepositorySnapshot;

/**
 * A project folder to work on. For a GitHub repository it is a temporary stand-in
 * that is deleted on {@link #close()}; use it in try-with-resources.
 */
public final class ProjectWorkspace implements AutoCloseable {

    private final Path path;
    private final boolean temporary;

    private ProjectWorkspace(Path path, boolean temporary) {
        this.path = path;
        this.temporary = temporary;
    }

    static ProjectWorkspace local(Path path) {
        return new ProjectWorkspace(path, false);
    }

    static ProjectWorkspace temporary(Path path) {
        return new ProjectWorkspace(path, true);
    }

    public Path path() {
        return path;
    }

    @Override
    public void close() {
        if (temporary) {
            RepositorySnapshot.delete(path);
        }
    }
}
