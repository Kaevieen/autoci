package com.autoci.rules;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.autoci.model.AIRecommendation;
import com.autoci.model.CIConfiguration;
import com.autoci.model.ProjectInfo;
import com.autoci.model.Trigger;

/**
 * Decides the final CI configuration from scanner facts and (optional) AI suggestions.
 *
 * <p>Starts from safe defaults built from the facts, then lets each AI suggestion
 * replace a default only if it passes the rules. Detected facts always win over the AI.
 * Deterministic and AI-free: the same inputs always give the same result.
 */
@Component
public class RulesEngine {

    /** Settings that make up a configuration while the rules are being applied. */
    private static final class Draft {
        Set<Trigger> triggers;
        String javaVersion;
        boolean mavenCache;
        boolean runTests;
        String testCommand;
        String buildCommand;
    }

    public RulesResult apply(ProjectInfo project, AIRecommendation recommendation) {
        CIConfiguration defaults = CIConfiguration.defaultFor(project);
        if (recommendation == null) {
            return new RulesResult(defaults, List.of());
        }

        Draft draft = draftFrom(defaults);
        List<RuleDecision> decisions = new ArrayList<>();
        applyTriggers(recommendation, draft, decisions);
        applyJavaVersion(recommendation, project, draft, decisions);
        applyRunTests(recommendation, project, draft, decisions);
        applyMavenCache(recommendation, draft, decisions);
        applyTestCommand(recommendation, draft, decisions);
        applyBuildCommand(recommendation, draft, decisions);

        CIConfiguration configuration = new CIConfiguration(defaults.workflowName(), defaults.branch(),
                draft.triggers, draft.javaVersion, draft.mavenCache, draft.runTests,
                draft.testCommand, draft.buildCommand);
        return new RulesResult(configuration, decisions);
    }

    private static Draft draftFrom(CIConfiguration defaults) {
        Draft draft = new Draft();
        draft.triggers = defaults.triggers();
        draft.javaVersion = defaults.javaVersion();
        draft.mavenCache = defaults.mavenCache();
        draft.runTests = defaults.runTests();
        draft.testCommand = defaults.testCommand();
        draft.buildCommand = defaults.buildCommand();
        return draft;
    }

    /** The parser already dropped unknown triggers, so any that remain are allowed. */
    private static void applyTriggers(AIRecommendation rec, Draft draft, List<RuleDecision> decisions) {
        if (rec.triggers().isEmpty()) {
            return;
        }
        draft.triggers = rec.triggers();
        String names = rec.triggers().stream().map(t -> t.name().toLowerCase(Locale.ROOT)).collect(Collectors.joining(", "));
        decisions.add(RuleDecision.accept("triggers", names, "Supported triggers"));
    }

    private static void applyJavaVersion(AIRecommendation rec, ProjectInfo project, Draft draft,
            List<RuleDecision> decisions) {
        String suggested = rec.javaVersion();
        if (suggested == null) {
            return;
        }
        if (!CIPolicy.isSupportedJavaVersion(suggested)) {
            decisions.add(RuleDecision.reject("javaVersion", suggested,
                    "Not a supported Java version " + CIPolicy.SUPPORTED_JAVA_VERSIONS));
        } else if (project.javaVersion() != null && !project.javaVersion().equals(suggested)) {
            decisions.add(RuleDecision.reject("javaVersion", suggested,
                    "pom.xml declares Java " + project.javaVersion() + "; detected facts take priority"));
        } else {
            draft.javaVersion = suggested;
            decisions.add(RuleDecision.accept("javaVersion", suggested, "Supported Java version"));
        }
    }

    private static void applyRunTests(AIRecommendation rec, ProjectInfo project, Draft draft,
            List<RuleDecision> decisions) {
        Boolean suggested = rec.runTests();
        if (suggested == null) {
            return;
        }
        if (suggested && !project.hasTests()) {
            decisions.add(RuleDecision.reject("runTests", true, "The project has no src/test/java folder"));
        } else if (!suggested && project.hasTests()) {
            decisions.add(RuleDecision.reject("runTests", false,
                    "The project has tests; AutoCI keeps them running in CI"));
        } else {
            draft.runTests = suggested;
            decisions.add(RuleDecision.accept("runTests", suggested, "Matches the project"));
        }
    }

    private static void applyMavenCache(AIRecommendation rec, Draft draft, List<RuleDecision> decisions) {
        if (rec.useMavenCache() != null) {
            draft.mavenCache = rec.useMavenCache();
            decisions.add(RuleDecision.accept("useMavenCache", rec.useMavenCache(), "Either choice is safe"));
        }
    }

    private static void applyTestCommand(AIRecommendation rec, Draft draft, List<RuleDecision> decisions) {
        String suggested = rec.testCommand();
        if (suggested == null) {
            return;
        }
        if (!draft.runTests) {
            decisions.add(RuleDecision.reject("testCommand", suggested, "The workflow has no test step"));
        } else if (applyCommand(suggested, "testCommand", decisions)) {
            draft.testCommand = suggested;
        }
    }

    private static void applyBuildCommand(AIRecommendation rec, Draft draft, List<RuleDecision> decisions) {
        String suggested = rec.buildCommand();
        if (suggested != null && applyCommand(suggested, "buildCommand", decisions)) {
            draft.buildCommand = suggested;
        }
    }

    /** Records the decision for a command and returns whether it was accepted. */
    private static boolean applyCommand(String command, String setting, List<RuleDecision> decisions) {
        if (CIPolicy.isGeneratableCommand(command)) {
            decisions.add(RuleDecision.accept(setting, command, "A plain Maven command"));
            return true;
        }
        decisions.add(RuleDecision.reject(setting, command,
                "Only a single plain mvn command is allowed (no ./mvnw, &&, ;, |, $ or line breaks)"));
        return false;
    }
}
