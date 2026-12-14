package com.autoci.service;

import java.util.List;

import com.autoci.generator.GeneratedFile;
import com.autoci.rules.RuleDecision;
import com.autoci.validator.ValidationResult;

/**
 * A generated file, its validation result, and what happened to each AI suggestion.
 *
 * @param decisions empty when the file was generated without AI suggestions
 */
public record GenerationResult(GeneratedFile file, ValidationResult validation, List<RuleDecision> decisions) {

    public GenerationResult {
        decisions = decisions == null ? List.of() : List.copyOf(decisions);
    }
}
