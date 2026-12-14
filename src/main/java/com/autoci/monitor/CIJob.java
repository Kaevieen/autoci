package com.autoci.monitor;

import java.util.List;

/** One job of a run, with the names of the steps that failed (the place to look first). */
public record CIJob(long id, String name, CIState state, String url, List<String> failedSteps) {
}
