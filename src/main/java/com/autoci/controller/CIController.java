package com.autoci.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.autoci.service.CIGenerationService;
import com.autoci.service.GenerationResult;
import com.autoci.validator.CIValidator;
import com.autoci.validator.ValidationResult;

/** CI generation and validation. Nothing here writes to disk: generate returns a preview. */
@RestController
@RequestMapping("/api/ci")
public class CIController {

    /** Real workflow files are a few KB; this stops huge bodies from tying up the parser. */
    static final int MAX_WORKFLOW_CHARS = 100_000;

    private final CIGenerationService generationService;
    private final CIValidator validator;

    public CIController(CIGenerationService generationService, CIValidator validator) {
        this.generationService = generationService;
        this.validator = validator;
    }

    @PostMapping("/generate")
    public GenerationResult generate(@RequestBody GenerateRequest request) {
        return generationService.preview(request.toPath(), request.recommendation());
    }

    @PostMapping("/validate")
    public ValidationResult validate(@RequestBody ValidateRequest request) {
        if (request.content() != null && request.content().length() > MAX_WORKFLOW_CHARS) {
            throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE,
                    "Workflow is larger than " + MAX_WORKFLOW_CHARS + " characters");
        }
        return validator.validate(request.content());
    }
}
