package com.autoci.monitor;

/**
 * A run's or job's state in plain terms. GitHub reports two fields (status and
 * conclusion) with many values; this folds them into the few a user cares about.
 */
public enum CIState {
    SUCCESS, FAILURE, CANCELLED, SKIPPED, RUNNING, QUEUED, NEEDS_ACTION, UNKNOWN;

    /** Deterministic mapping of GitHub's status/conclusion pair. Unknown values give UNKNOWN, never an error. */
    public static CIState of(String status, String conclusion) {
        if (!"completed".equals(status)) {
            return switch (status == null ? "" : status) {
                case "in_progress" -> RUNNING;
                case "queued", "waiting", "requested", "pending" -> QUEUED;
                default -> UNKNOWN;
            };
        }
        return switch (conclusion == null ? "" : conclusion) {
            case "success" -> SUCCESS;
            case "failure", "timed_out", "startup_failure" -> FAILURE;
            case "cancelled" -> CANCELLED;
            case "skipped", "neutral", "stale" -> SKIPPED;
            case "action_required" -> NEEDS_ACTION;
            default -> UNKNOWN;
        };
    }

    /** Still going: worth checking again later. */
    public boolean isActive() {
        return this == RUNNING || this == QUEUED;
    }
}
