package com.autoci.generator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GeneratedFileWriterTest {

    private final GeneratedFileWriter writer = new GeneratedFileWriter();

    @TempDir
    Path project;

    @Test
    void writesFileAndCreatesFolders() throws IOException {
        Path written = writer.write(project, new GeneratedFile(".github/workflows/ci.yml", "name: CI\n"));

        assertThat(written).isEqualTo(project.resolve(".github/workflows/ci.yml"));
        assertThat(Files.readString(written)).isEqualTo("name: CI\n");
    }

    @Test
    void neverOverwritesAnExistingFile() throws IOException {
        Path existing = project.resolve("ci.yml");
        Files.writeString(existing, "my own workflow");

        assertThatThrownBy(() -> writer.write(project, new GeneratedFile("ci.yml", "new")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already exists");
        assertThat(Files.readString(existing)).isEqualTo("my own workflow");
    }

    @Test
    void refusesToWriteOutsideTheProject() {
        assertThatThrownBy(() -> writer.write(project, new GeneratedFile("../escape.yml", "x")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("outside the project");
    }
}
