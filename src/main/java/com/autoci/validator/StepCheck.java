package com.autoci.validator;

import static com.autoci.validator.WorkflowCheck.asList;
import static com.autoci.validator.WorkflowCheck.asMap;

import java.util.List;
import java.util.Map;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.autoci.rules.CIPolicy;

/** Each step: only allowlisted actions, supported Java/Node.js versions, allowed commands. */
@Component
@Order(2)
public class StepCheck implements WorkflowCheck {

    /** Allowed actions and their current major version. */
    static final Map<String, String> ALLOWED_ACTIONS = Map.of(
            "actions/checkout", "v7",
            "actions/setup-java", "v6",
            "actions/setup-node", "v7");

    @Override
    public void check(Map<?, ?> workflow, Findings findings) {
        asMap(workflow.get("jobs")).forEach((jobName, job) -> {
            int number = 0;
            for (Object step : asList(asMap(job).get("steps"))) {
                number++;
                checkStep(asMap(step), "Job '" + jobName + "' step " + number, findings);
            }
        });
    }

    private static void checkStep(Map<?, ?> step, String where, Findings findings) {
        Object uses = step.get("uses");
        Object run = step.get("run");
        if ((uses == null) == (run == null)) {
            findings.error(where + " must have exactly one of 'uses' or 'run'");
        } else if (uses != null) {
            checkAction(String.valueOf(uses), step, where, findings);
        } else {
            checkCommand(String.valueOf(run).strip(), where, findings);
        }
    }

    private static void checkAction(String uses, Map<?, ?> step, String where, Findings findings) {
        int at = uses.indexOf('@');
        if (at < 0) {
            findings.error(where + ": '" + uses + "' must pin a version, e.g. " + uses + "@v1");
            return;
        }
        String action = uses.substring(0, at);
        String version = uses.substring(at + 1);
        String current = ALLOWED_ACTIONS.get(action);
        if (current == null) {
            findings.error(where + ": action '" + action + "' is not on AutoCI's allowlist");
            return;
        }
        if (!current.equals(version)) {
            findings.warning(where + ": " + action + "@" + version + " is not the current version ("
                    + current + ")");
        }
        Map<?, ?> with = asMap(step.get("with"));
        if (action.equals("actions/setup-java")) {
            checkVersion(with.get("java-version"), "setup-java", "java-version", "Java", CIPolicy.SUPPORTED_JAVA_VERSIONS,
                    where, findings);
        } else if (action.equals("actions/setup-node")) {
            checkVersion(with.get("node-version"), "setup-node", "node-version", "Node.js", CIPolicy.SUPPORTED_NODE_VERSIONS,
                    where, findings);
        }
    }

    private static void checkVersion(Object version, String action, String input, String runtime,
            List<String> supported, String where, Findings findings) {
        if (version == null) {
            findings.error(where + ": " + action + " needs a '" + input + "'");
        } else if (!supported.contains(String.valueOf(version))) {
            findings.error(where + ": unsupported " + runtime + " version '" + version + "' (supported: "
                    + supported + ")");
        }
    }

    private static void checkCommand(String command, String where, Findings findings) {
        if (!CIPolicy.isAllowedCommand(command)) {
            findings.error(where + ": command not allowed; only one mvn, ./mvnw or npm command "
                    + "with plain arguments may run");
        }
    }
}
