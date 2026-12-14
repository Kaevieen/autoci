package com.autoci.generator;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

import org.springframework.stereotype.Component;

/**
 * Saves a {@link GeneratedFile} inside a project folder.
 *
 * <p>Never overwrites: an existing file may hold the user's own work.
 */
@Component
public class GeneratedFileWriter {

    /** Writes the file and returns where it was written. */
    public Path write(Path projectRoot, GeneratedFile file) {
        Path root = projectRoot.toAbsolutePath().normalize();
        Path target = root.resolve(file.path()).normalize();
        if (!target.startsWith(root)) {
            throw new IllegalArgumentException("Refusing to write outside the project: " + file.path());
        }
        try {
            Files.createDirectories(target.getParent());
            // CREATE_NEW fails if the file exists, with no gap between "check" and "write".
            Files.writeString(target, file.content(), StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
            return target;
        } catch (FileAlreadyExistsException e) {
            throw new IllegalStateException(
                    file.path() + " already exists; delete or rename it first", e);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not write " + target, e);
        }
    }
}
