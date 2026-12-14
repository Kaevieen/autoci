package com.autoci.monitor;

import java.util.List;

/**
 * A repository's CI at a glance: the state of the newest run (NONE if it has
 * never run) and the recent runs, newest first.
 */
public record CIStatus(String repository, String latest, List<CIRun> runs) {

    static final String NONE = "NONE";
}
