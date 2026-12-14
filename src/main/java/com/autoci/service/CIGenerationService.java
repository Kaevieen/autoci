package com.autoci.service;

import java.nio.file.Path;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.autoci.generator.CIGenerator;
import com.autoci.generator.GeneratedFile;
import com.autoci.generator.GeneratedFileWriter;
import com.autoci.model.AIRecommendation;
import com.autoci.model.ProjectInfo;
import com.autoci.rules.RulesEngine;
import com.autoci.rules.RulesResult;
import com.autoci.scanner.ProjectScanner;
import com.autoci.validator.CIValidator;
import com.autoci.validator.ValidationResult;

/**
 * Runs the whole pipeline: scan → rules (with optional AI suggestions) → generate → validate.
 *
 * <p>Holds no logic of its own; it only connects the components in order.
 * The command line (now) and the REST API (Phase 9) both call this.
 */
@Service
public class CIGenerationService {

    private static final Logger log = LoggerFactory.getLogger(CIGenerationService.class);

    private final ProjectScanner scanner;
    private final RulesEngine rulesEngine;
    private final CIGenerator generator;
    private final CIValidator validator;
    private final GeneratedFileWriter writer;

    public CIGenerationService(ProjectScanner scanner, RulesEngine rulesEngine, CIGenerator generator,
            CIValidator validator, GeneratedFileWriter writer) {
        this.scanner = scanner;
        this.rulesEngine = rulesEngine;
        this.generator = generator;
        this.validator = validator;
        this.writer = writer;
    }

    /** Generates and validates the CI file from scanner facts alone. Nothing is saved. */
    public GenerationResult preview(Path projectRoot) {
        return preview(projectRoot, null);
    }

    /**
     * Generates and validates the CI file. AI suggestions, if given, pass through the
     * Rules Engine first; the result lists what was accepted or rejected. Nothing is saved.
     */
    public GenerationResult preview(Path projectRoot, AIRecommendation recommendation) {
        ProjectInfo project = scanner.scan(projectRoot);
        RulesResult rules = rulesEngine.apply(project, recommendation);
        GeneratedFile file = generator.generate(rules.configuration());
        return new GenerationResult(file, validator.validate(file.content()), rules.decisions());
    }

    /** Generates, validates and saves the CI file. Returns the file's location. */
    public Path generateAndWrite(Path projectRoot) {
        GenerationResult preview = preview(projectRoot);
        GeneratedFile file = preview.file();
        ValidationResult result = preview.validation();
        if (!result.valid()) {
            throw new IllegalStateException("Generated workflow failed validation: " + result.errors());
        }
        result.warnings().forEach(warning -> log.warn("Validation warning: {}", warning));
        Path written = writer.write(projectRoot, file);
        log.info("Wrote {}", written);
        return written;
    }
}
