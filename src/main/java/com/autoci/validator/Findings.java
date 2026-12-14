package com.autoci.validator;

import java.util.ArrayList;
import java.util.List;

/** Collects errors and warnings while the checks run. */
public class Findings {

    private final List<String> errors = new ArrayList<>();
    private final List<String> warnings = new ArrayList<>();

    public void error(String message) {
        errors.add(message);
    }

    public void warning(String message) {
        warnings.add(message);
    }

    public ValidationResult toResult() {
        return new ValidationResult(errors, warnings);
    }
}
