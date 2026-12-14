package com.autoci.validator;

import java.util.List;
import java.util.Map;

/**
 * One rule (or group of related rules) applied to a parsed GitHub Actions workflow.
 *
 * <p>To add a rule, add an implementation annotated with {@code @Component};
 * the {@link CIValidator} picks it up automatically.
 */
public interface WorkflowCheck {

    void check(Map<?, ?> workflow, Findings findings);

    /** The value as a map, or an empty map if it is missing or not a map. */
    static Map<?, ?> asMap(Object value) {
        return value instanceof Map<?, ?> map ? map : Map.of();
    }

    /** The value as a list, or an empty list if it is missing or not a list. */
    static List<?> asList(Object value) {
        return value instanceof List<?> list ? list : List.of();
    }
}
