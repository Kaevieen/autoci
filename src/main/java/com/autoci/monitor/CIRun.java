package com.autoci.monitor;

/** One workflow run, as AutoCI shows it. */
public record CIRun(long id, String workflow, String title, String branch, String commit,
        String event, CIState state, String url, String createdAt) {
}
