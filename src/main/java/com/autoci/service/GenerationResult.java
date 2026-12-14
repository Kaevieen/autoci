package com.autoci.service;

import com.autoci.generator.GeneratedFile;
import com.autoci.validator.ValidationResult;

/** A generated file together with its validation result. */
public record GenerationResult(GeneratedFile file, ValidationResult validation) {
}
