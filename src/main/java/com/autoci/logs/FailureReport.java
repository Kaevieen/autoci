package com.autoci.logs;

import java.util.List;

/**
 * What went wrong in a CI log, found by deterministic rules. All text in it
 * has been redacted, so it is safe to show and (in Phase 18) to send to the AI.
 *
 * @param failedStep  the step that failed (e.g. "mvn -B test"), or null if unknown
 * @param errorLines  the most relevant error lines, at most {@link FailureLogParser#MAX_ERRORS}
 * @param failedTests failing tests as Class.method, at most {@link FailureLogParser#MAX_TESTS}
 * @param excerpt     the lines around the first error
 * @param truncated   true if only the end of a very large log was read
 */
public record FailureReport(FailureCategory category, String title, String hint, String failedStep,
        List<String> errorLines, List<String> failedTests, List<String> excerpt, boolean truncated) {
}
