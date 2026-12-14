package com.autoci.service;

import java.nio.file.Path;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.autoci.generator.CIGenerator;
import com.autoci.generator.GeneratedFile;
import com.autoci.generator.GeneratedFileWriter;
import com.autoci.model.CIConfiguration;
import com.autoci.model.ProjectInfo;
import com.autoci.scanner.ProjectScanner;

/**
 * Runs the whole pipeline: scan → configuration → generated file.
 *
 * <p>Holds no logic of its own; it only connects the components in order.
 * The command line (now) and the REST API (Phase 9) both call this.
 */
@Service
public class CIGenerationService {

    private static final Logger log = LoggerFactory.getLogger(CIGenerationService.class);

    private final ProjectScanner scanner;
    private final CIGenerator generator;
    private final GeneratedFileWriter writer;

    public CIGenerationService(ProjectScanner scanner, CIGenerator generator, GeneratedFileWriter writer) {
        this.scanner = scanner;
        this.generator = generator;
        this.writer = writer;
    }

    /** Scans the project and returns its CI file without saving it (a preview). */
    public GeneratedFile generate(Path projectRoot) {
        ProjectInfo project = scanner.scan(projectRoot);
        CIConfiguration config = CIConfiguration.defaultFor(project);
        return generator.generate(config);
    }

    /** Generates the CI file and saves it in the project. Returns the file's location. */
    public Path generateAndWrite(Path projectRoot) {
        Path written = writer.write(projectRoot, generate(projectRoot));
        log.info("Wrote {}", written);
        return written;
    }
}
