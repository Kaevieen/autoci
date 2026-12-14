package com.autoci.model;

import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * The AI's suggested CI settings, structurally checked but NOT yet approved.
 *
 * <p>A null value (or empty triggers) means the AI gave no opinion. Values are kept
 * exactly as sent, so the Rules Engine (Phase 14) judges what the AI really said:
 * cleaning a command here could hide something suspicious in it.
 *
 * @param triggers      suggested events; empty = no opinion
 * @param javaVersion   e.g. "21"
 * @param runTests      whether CI should run tests
 * @param useMavenCache whether CI should cache Maven downloads
 * @param testCommand   e.g. "mvn -B test"
 * @param buildCommand  e.g. "mvn -B package"
 * @param reasons       short explanations for the user, at most 5
 */
public record AIRecommendation(
        Set<Trigger> triggers,
        String javaVersion,
        Boolean runTests,
        Boolean useMavenCache,
        String testCommand,
        String buildCommand,
        List<String> reasons) {

    public AIRecommendation {
        // EnumSet keeps a fixed order (PUSH, PULL_REQUEST), so JSON output is the same every run.
        triggers = triggers == null || triggers.isEmpty()
                ? Set.of()
                : Collections.unmodifiableSet(EnumSet.copyOf(triggers));
        reasons = reasons == null ? List.of() : List.copyOf(reasons);
    }
}
