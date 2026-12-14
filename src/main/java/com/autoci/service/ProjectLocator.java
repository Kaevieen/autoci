package com.autoci.service;

import java.nio.file.Path;

import org.springframework.stereotype.Service;

import com.autoci.github.GitHubRepository;
import com.autoci.github.RepositorySnapshot;
import com.autoci.scanner.InvalidProjectPathException;

/** Turns "a folder on this machine" or "a GitHub repository" into a folder the scanner can read. */
@Service
public class ProjectLocator {

    private final RepositorySnapshot snapshot;

    public ProjectLocator(RepositorySnapshot snapshot) {
        this.snapshot = snapshot;
    }

    /** Exactly one of the two must be given. */
    public ProjectWorkspace open(String projectPath, String repository) {
        boolean hasPath = projectPath != null && !projectPath.isBlank();
        boolean hasRepo = repository != null && !repository.isBlank();
        if (hasPath == hasRepo) {
            // Path.of("") would silently mean "the server's own folder", so blank is never accepted.
            throw new InvalidProjectPathException("Give either projectPath or repository");
        }
        if (hasPath) {
            return ProjectWorkspace.local(Path.of(projectPath.strip()));
        }
        GitHubRepository repo;
        try {
            repo = GitHubRepository.parse(repository);
        } catch (IllegalArgumentException e) {
            throw new InvalidProjectPathException(e.getMessage());
        }
        return ProjectWorkspace.temporary(snapshot.create(repo));
    }
}
