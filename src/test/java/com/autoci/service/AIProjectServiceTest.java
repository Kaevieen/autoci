package com.autoci.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AIProjectServiceTest {

    @TempDir
    Path project;

    @Test
    void listsSortedNamesWithFolderMarkersAndSkipsHiddenEntries() throws IOException {
        Files.writeString(project.resolve("pom.xml"), "<project/>");
        Files.writeString(project.resolve(".env"), "AI_API_KEY=secret");
        Files.createDirectories(project.resolve("src"));
        Files.createDirectories(project.resolve(".git"));

        assertThat(AIProjectService.topLevelEntries(project)).containsExactly("pom.xml", "src/");
    }

    @Test
    void unreadableFolderGivesEmptyList() {
        assertThat(AIProjectService.topLevelEntries(project.resolve("missing"))).isEmpty();
    }
}
