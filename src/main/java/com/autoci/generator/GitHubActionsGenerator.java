package com.autoci.generator;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Component;

import com.autoci.model.CIConfiguration;
import com.autoci.model.Trigger;

/** Generates .github/workflows/ci.yml from the Java/Maven template. */
@Component
public class GitHubActionsGenerator implements CIGenerator {

    static final String WORKFLOW_PATH = ".github/workflows/ci.yml";
    static final String TEMPLATE = "github-actions/java-maven.yml";

    private final TemplateRenderer renderer;

    public GitHubActionsGenerator(TemplateRenderer renderer) {
        this.renderer = renderer;
    }

    @Override
    public GeneratedFile generate(CIConfiguration config) {
        Objects.requireNonNull(config, "config must not be null");
        return new GeneratedFile(WORKFLOW_PATH, renderer.render(TEMPLATE, templateValues(config)));
    }

    /** Maps the configuration onto the template's variable names. */
    private static Map<String, Object> templateValues(CIConfiguration config) {
        Map<String, Object> values = new HashMap<>();
        values.put("workflowName", config.workflowName());
        values.put("branch", config.branch());
        values.put("onPush", config.triggers().contains(Trigger.PUSH));
        values.put("onPullRequest", config.triggers().contains(Trigger.PULL_REQUEST));
        values.put("javaVersion", config.javaVersion());
        values.put("mavenCache", config.mavenCache());
        values.put("runTests", config.runTests());
        values.put("testCommand", config.testCommand());
        values.put("buildCommand", config.buildCommand());
        return values;
    }
}
