package com.autoci.github;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.autoci.github.GitHubClient.Tree;
import com.autoci.github.GitHubClient.TreeEntry;

/**
 * Builds a small local stand-in for a GitHub repository, so the existing scanner
 * can read it without changes.
 *
 * <p>Only what detection needs is recreated: folders (up to 3 levels deep), empty
 * placeholder files for root-level names, and the real content of the build files
 * the detectors read (pom.xml, package.json, .nvmrc, .node-version).
 * No source code is ever downloaded.
 */
@Component
public class RepositorySnapshot {

    private static final Logger log = LoggerFactory.getLogger(RepositorySnapshot.class);

    static final int MAX_DEPTH = 3;
    static final int MAX_ENTRIES = 20_000;
    /** Small build files whose content detection needs. Fixed names: never taken from the repository. */
    static final List<String> BUILD_FILES = List.of("pom.xml", "package.json", ".nvmrc", ".node-version");

    private final GitHubClient github;

    public RepositorySnapshot(GitHubClient github) {
        this.github = github;
    }

    /** Creates the stand-in in a new temporary folder. The caller must delete it. */
    public Path create(GitHubRepository repo) {
        String branch = github.defaultBranch(repo);
        String commit = github.branchHead(repo, branch);
        Tree tree = github.tree(repo, commit);
        if (tree.truncated()) {
            log.warn("{} is very large: GitHub listed only part of it", repo);
        }
        Path root = createTempFolder();
        try {
            int count = 0;
            for (TreeEntry entry : tree.tree()) {
                if (++count > MAX_ENTRIES) {
                    break;
                }
                recreate(root, entry);
            }
            for (String name : BUILD_FILES) {
                if (Files.exists(root.resolve(name))) {
                    String content = github.fileContent(repo, name, commit);
                    Files.writeString(root.resolve(name), content == null ? "" : content);
                }
            }
            return root;
        } catch (IOException | RuntimeException e) {
            delete(root);
            throw e instanceof IOException io ? new UncheckedIOException(io) : (RuntimeException) e;
        }
    }

    private static void recreate(Path root, TreeEntry entry) throws IOException {
        Path target = safeResolve(root, entry.path());
        if (target == null) {
            return;
        }
        int depth = root.relativize(target).getNameCount();
        if (entry.isFolder() && depth <= MAX_DEPTH) {
            Files.createDirectories(target);
        } else if (!entry.isFolder() && depth == 1) {
            Files.createFile(target); // empty: only the name matters
        }
    }

    /** Returns the path inside root, or null for anything that could escape it. */
    static Path safeResolve(Path root, String path) {
        if (path == null || path.isEmpty() || path.startsWith("/") || path.contains("\\")) {
            return null;
        }
        Path target = root.resolve(path).normalize();
        return target.startsWith(root) && !target.equals(root) ? target : null;
    }

    private static Path createTempFolder() {
        try {
            return Files.createTempDirectory("autoci-github-");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Deletes a stand-in folder and everything in it. */
    public static void delete(Path root) {
        try (var paths = Files.walk(root)) {
            paths.sorted(java.util.Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
        } catch (IOException e) {
            log.warn("Could not delete {}: {}", root, e.getMessage());
        }
    }
}
