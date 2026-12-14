package com.autoci.scanner;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.autoci.model.ProjectInfo;

/**
 * Entry point for project analysis: checks the path, then asks each
 * {@link ProjectDetector} in turn until one recognises the project.
 *
 * <p>Purely deterministic: no AI is involved here.
 */
@Service
public class ProjectScanner {

    private static final Logger log = LoggerFactory.getLogger(ProjectScanner.class);

    private final List<ProjectDetector> detectors;

    public ProjectScanner(List<ProjectDetector> detectors) {
        this.detectors = List.copyOf(detectors);
    }

    public ProjectInfo scan(Path projectRoot) {
        Path root = validate(projectRoot);
        log.info("Scanning project at {}", root);

        for (ProjectDetector detector : detectors) {
            if (detector.supports(root)) {
                log.info("Project recognised by {}", detector.getClass().getSimpleName());
                return detector.detect(root);
            }
        }

        log.info("No detector recognised the project at {}", root);
        return ProjectInfo.unknown(root.toString());
    }

    private Path validate(Path projectRoot) {
        if (projectRoot == null) {
            throw new InvalidProjectPathException("Project path must not be empty");
        }
        Path root = projectRoot.toAbsolutePath().normalize();
        if (!Files.isDirectory(root)) {
            throw new InvalidProjectPathException("Not a directory: " + root);
        }
        if (!Files.isReadable(root)) {
            throw new InvalidProjectPathException("Directory is not readable: " + root);
        }
        return root;
    }
}
