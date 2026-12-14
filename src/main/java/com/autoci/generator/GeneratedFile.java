package com.autoci.generator;

import java.util.Objects;

/**
 * A file produced by a generator.
 *
 * @param path    where it belongs, relative to the project root
 * @param content the file's text
 */
public record GeneratedFile(String path, String content) {

    public GeneratedFile {
        Objects.requireNonNull(path, "path must not be null");
        Objects.requireNonNull(content, "content must not be null");
    }
}
