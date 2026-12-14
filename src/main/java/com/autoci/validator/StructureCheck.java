package com.autoci.validator;

import static com.autoci.validator.WorkflowCheck.asList;
import static com.autoci.validator.WorkflowCheck.asMap;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Required top-level fields, safe triggers and token permissions. */
@Component
@Order(1)
public class StructureCheck implements WorkflowCheck {

    @Override
    public void check(Map<?, ?> workflow, Findings findings) {
        if (!workflow.containsKey("name")) {
            findings.warning("No 'name': GitHub will show the file path instead");
        }
        checkTriggers(triggersOf(workflow), findings);
        checkPermissions(workflow.get("permissions"), findings);
        checkJobs(workflow.get("jobs"), findings);
    }

    /**
     * YAML 1.1 reads a bare {@code on} key as the boolean {@code true},
     * so the "on:" section may be stored under either key.
     */
    private static Object triggersOf(Map<?, ?> workflow) {
        return workflow.containsKey("on") ? workflow.get("on") : workflow.get(Boolean.TRUE);
    }

    private static void checkTriggers(Object on, Findings findings) {
        Collection<?> events = switch (on) {
            case null -> List.of();
            case String single -> List.of(single);
            case List<?> list -> list;
            case Map<?, ?> map -> map.keySet();
            default -> List.of();
        };
        if (events.isEmpty()) {
            findings.error("Missing 'on': the workflow has no triggers");
        }
        if (events.contains("pull_request_target")) {
            findings.error("'pull_request_target' runs untrusted pull request code with "
                    + "repository secrets; use 'pull_request' instead");
        }
    }

    private static void checkPermissions(Object permissions, Findings findings) {
        if (permissions == null) {
            findings.warning("No 'permissions': the job gets the repository's default "
                    + "token permissions, which may include write access");
        } else if ("write-all".equals(permissions) || asMap(permissions).containsValue("write")) {
            findings.warning("Write permissions granted: a build-and-test pipeline only needs "
                    + "'contents: read'");
        }
    }

    private static void checkJobs(Object jobs, Findings findings) {
        Map<?, ?> jobMap = asMap(jobs);
        if (jobMap.isEmpty()) {
            findings.error("Missing 'jobs': the workflow does nothing");
            return;
        }
        jobMap.forEach((name, job) -> {
            Map<?, ?> fields = asMap(job);
            if (!fields.containsKey("runs-on")) {
                findings.error("Job '" + name + "' is missing 'runs-on'");
            }
            if (asList(fields.get("steps")).isEmpty()) {
                findings.error("Job '" + name + "' has no 'steps'");
            }
        });
    }
}
