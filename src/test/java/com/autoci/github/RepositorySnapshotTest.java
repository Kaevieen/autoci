package com.autoci.github;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.autoci.github.GitHubClient.Tree;
import com.autoci.github.GitHubClient.TreeEntry;
import com.autoci.model.BuildTool;
import com.autoci.model.Language;
import com.autoci.model.ProjectInfo;
import com.autoci.scanner.ProjectScanner;
import com.autoci.scanner.maven.MavenDetector;
import com.autoci.scanner.maven.PomReader;

class RepositorySnapshotTest {

    private static final GitHubRepository REPO = new GitHubRepository("octo", "app");
    private static final String POM = """
            <project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>a</artifactId>
            <version>1</version><properties><java.version>17</java.version></properties></project>
            """;

    private final GitHubClient github = mock(GitHubClient.class);
    private Path snapshot;

    @AfterEach
    void cleanUp() {
        if (snapshot != null) {
            RepositorySnapshot.delete(snapshot);
        }
    }

    private Path snapshotOf(TreeEntry... entries) {
        when(github.defaultBranch(REPO)).thenReturn("main");
        when(github.branchHead(REPO, "main")).thenReturn("abc");
        when(github.tree(REPO, "abc")).thenReturn(new Tree(List.of(entries), false));
        when(github.fileContent(any(), any(), any())).thenReturn(POM);
        snapshot = new RepositorySnapshot(github).create(REPO);
        return snapshot;
    }

    private static TreeEntry folder(String path) {
        return new TreeEntry(path, "tree");
    }

    private static TreeEntry file(String path) {
        return new TreeEntry(path, "blob");
    }

    @Test
    void recreatesWhatTheScannerNeeds() throws IOException {
        Path root = snapshotOf(file("pom.xml"), file("README.md"), folder("src"), folder("src/main"),
                folder("src/main/java"), folder("src/test"), folder("src/test/java"),
                folder("src/main/java/com"), file("src/main/java/App.java"));

        assertThat(Files.readString(root.resolve("pom.xml"))).isEqualTo(POM);
        assertThat(root.resolve("README.md")).isEmptyFile();
        assertThat(root.resolve("src/test/java")).isDirectory();
        assertThat(root.resolve("src/main/java/com")).doesNotExist(); // deeper than needed
        assertThat(root.resolve("src/main/java/App.java")).doesNotExist(); // source code is never copied

        ProjectInfo info = new ProjectScanner(List.of(new MavenDetector(new PomReader()))).scan(root);
        assertThat(info.language()).isEqualTo(Language.JAVA);
        assertThat(info.buildTool()).isEqualTo(BuildTool.MAVEN);
        assertThat(info.runtimeVersion()).isEqualTo("17");
        assertThat(info.hasTests()).isTrue();
    }

    @Test
    void unsafePathsAreIgnored() {
        Path root = snapshotOf(folder("../escape"), folder("/etc"), file("a\\b"), folder("ok"));

        assertThat(root.resolve("ok")).isDirectory();
        assertThat(root.getParent().resolve("escape")).doesNotExist();
    }

    @Test
    void deleteRemovesTheWholeSnapshot() {
        Path root = snapshotOf(folder("src"), folder("src/main"));

        RepositorySnapshot.delete(root);

        assertThat(root).doesNotExist();
        snapshot = null;
    }
}
