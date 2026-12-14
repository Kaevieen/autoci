package com.autoci.validator;

import java.util.List;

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

    /** Valid means no errors; warnings are allowed. */
    public boolean valid() {
        return errors.isEmpty();
    }
}
