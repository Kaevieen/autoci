package com.autoci.validator;

import static com.autoci.validator.WorkflowCheck.asList;
import static com.autoci.validator.WorkflowCheck.asMap;

import java.util.Map;
import java.util.List;
import java.util.regex.Pattern;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Each step: only allowlisted actions, supported Java versions, allowed commands. */
@Component
@Order(2)
public class StepCheck implements WorkflowCheck {

    /** Allowed actions and their current major version. */
    static final Map<String, String> ALLOWED_ACTIONS = Map.of(
            "actions/checkout", "v7",
            "actions/setup-java", "v6");

    /** Java LTS releases available from Temurin. */
    static final List<String> SUPPORTED_JAVA_VERSIONS = List.of("8", "11", "17", "21", "25");

    /**
     * Maven or the Maven wrapper with plain arguments only. Characters such as
     * {@code ; | & $ `} are not allowed, so no second command can be chained on.
     */
    private static final Pattern ALLOWED_COMMAND = Pattern.compile("(mvn|\\./mvnw)( [-A-Za-z0-9.=:_,/]+)*");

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
        if (action.equals("actions/setup-java")) {
            checkJavaVersion(asMap(step.get("with")).get("java-version"), where, findings);
        }
    }

    private static void checkJavaVersion(Object version, String where, Findings findings) {
        if (version == null) {
            findings.error(where + ": setup-java needs a 'java-version'");
        } else if (!SUPPORTED_JAVA_VERSIONS.contains(String.valueOf(version))) {
            findings.error(where + ": unsupported Java version '" + version + "' (supported: "
                    + SUPPORTED_JAVA_VERSIONS + ")");
        }
    }

    private static void checkCommand(String command, String where, Findings findings) {
        if (!ALLOWED_COMMAND.matcher(command).matches()) {
            findings.error(where + ": command not allowed; only mvn or ./mvnw with plain "
                    + "arguments may run");
        }
    }
}
