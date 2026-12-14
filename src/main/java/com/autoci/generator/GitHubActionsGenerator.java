package com.autoci.generator;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Component;

import com.autoci.model.CIConfiguration;
import com.autoci.model.Trigger;
import com.autoci.rules.StackRules;

/** Generates .github/workflows/ci.yml from the template of the configuration's stack. */
@Component
public class GitHubActionsGenerator implements CIGenerator {

    static final String WORKFLOW_PATH = ".github/workflows/ci.yml";

    private final TemplateRenderer renderer;

    public GitHubActionsGenerator(TemplateRenderer renderer) {
        this.renderer = renderer;
    }

    @Override
    public GeneratedFile generate(CIConfiguration config) {
        Objects.requireNonNull(config, "config must not be null");
        return new GeneratedFile(WORKFLOW_PATH, renderer.render(StackRules.of(config.stack()).template(), templateValues(config)));
    }

    /** Maps the configuration onto the template's variable names. */
    private static Map<String, Object> templateValues(CIConfiguration config) {
        Map<String, Object> values = new HashMap<>();
        values.put("workflowName", config.workflowName());
        values.put("branch", config.branch());
        values.put("onPush", config.triggers().contains(Trigger.PUSH));
        values.put("onPullRequest", config.triggers().contains(Trigger.PULL_REQUEST));
        values.put("runtimeVersion", config.runtimeVersion());
        values.put("cache", config.cache());
        values.put("installCommand", config.installCommand());
        values.put("runTests", config.runTests());
        values.put("testCommand", config.testCommand());
        values.put("buildCommand", config.buildCommand());
        return values;
    }
}
