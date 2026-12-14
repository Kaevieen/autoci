package com.autoci.validator;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Outcome of validating a CI file.
 *
 * @param errors   problems that make the file unusable or unsafe
 * @param warnings things worth a look that don't block the file
 */
public record ValidationResult(List<String> errors, List<String> warnings) {

    public ValidationResult {
        errors = List.copyOf(errors);
        warnings = List.copyOf(warnings);
    }

    /** Valid means no errors; warnings are allowed. Included in JSON responses. */
    @JsonProperty("valid")
    public boolean valid() {
        return errors.isEmpty();
    }
}
