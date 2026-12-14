package com.autoci.service;

import java.nio.file.Path;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Command-line entry point, active only when started with --autoci.generate=PATH.
 *
 * <p>A stop-gap until the REST API (Phase 9): lets us generate a real ci.yml today.
 */
@Component
@ConditionalOnProperty("autoci.generate")
public class GenerateCommand implements ApplicationRunner {

    private final CIGenerationService service;
    private final String projectPath;

    public GenerateCommand(CIGenerationService service, @Value("${autoci.generate}") String projectPath) {
        this.service = service;
        this.projectPath = projectPath;
    }

    @Override
    public void run(ApplicationArguments args) {
        service.generateAndWrite(Path.of(projectPath));
    }
}
