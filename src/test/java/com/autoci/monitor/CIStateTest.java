package com.autoci.monitor;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CIStateTest {

    @ParameterizedTest
    @CsvSource(nullValues = "null", value = {
            "completed, success, SUCCESS",
            "completed, failure, FAILURE",
            "completed, timed_out, FAILURE",
            "completed, startup_failure, FAILURE",
            "completed, cancelled, CANCELLED",
            "completed, skipped, SKIPPED",
            "completed, neutral, SKIPPED",
            "completed, action_required, NEEDS_ACTION",
            "completed, something_new, UNKNOWN",
            "completed, null, UNKNOWN",
            "in_progress, null, RUNNING",
            "queued, null, QUEUED",
            "waiting, null, QUEUED",
            "null, null, UNKNOWN",
    })
    void mapsGitHubStatusAndConclusion(String status, String conclusion, CIState expected) {
        assertThat(CIState.of(status, conclusion)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"RUNNING, true", "QUEUED, true", "SUCCESS, false", "FAILURE, false"})
    void onlyRunningAndQueuedAreActive(CIState state, boolean active) {
        assertThat(state.isActive()).isEqualTo(active);
    }
}
