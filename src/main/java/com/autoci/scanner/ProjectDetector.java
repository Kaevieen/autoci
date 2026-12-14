package com.autoci.scanner;

import java.nio.file.Path;

import com.autoci.model.ProjectInfo;

/**
 * Recognises one kind of project (e.g. Maven, Gradle, Node).
 *
 * <p>To support a new ecosystem, add a new implementation annotated with
 * {@code @Component}; the {@link ProjectScanner} picks it up automatically.
 */
public interface ProjectDetector {

    /** Quick check: does this detector recognise the project? (e.g. "is there a pom.xml?") */
    boolean supports(Path projectRoot);

    /** Full inspection. Only called when {@link #supports(Path)} returned true. */
    ProjectInfo detect(Path projectRoot);
}
