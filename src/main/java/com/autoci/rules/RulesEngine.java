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
        String runtimeVersion;
        boolean cache;
        boolean runTests;
        String testCommand;
        String buildCommand;
    }

    public RulesResult apply(ProjectInfo project, AIRecommendation recommendation) {
        StackRules rules = StackRules.forProject(project);
        CIConfiguration defaults = rules.defaults(project);
        if (recommendation == null) {
            return new RulesResult(defaults, List.of());
        }

        Draft draft = draftFrom(defaults);
        List<RuleDecision> decisions = new ArrayList<>();
        applyTriggers(recommendation, draft, decisions);
        applyRuntimeVersion(recommendation, project, rules, draft, decisions);
        applyRunTests(recommendation, project, draft, decisions);
        applyCache(recommendation, project, rules, draft, decisions);
        applyTestCommand(recommendation, rules, draft, decisions);
        applyBuildCommand(recommendation, rules, draft, decisions);

        CIConfiguration configuration = new CIConfiguration(defaults.stack(), defaults.workflowName(),
                defaults.branch(), draft.triggers, draft.runtimeVersion, draft.cache, defaults.installCommand(),
                draft.runTests, draft.testCommand, draft.buildCommand);
        return new RulesResult(configuration, decisions);
    }

    private static Draft draftFrom(CIConfiguration defaults) {
        Draft draft = new Draft();
        draft.triggers = defaults.triggers();
        draft.runtimeVersion = defaults.runtimeVersion();
        draft.cache = defaults.cache();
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

    private static void applyRuntimeVersion(AIRecommendation rec, ProjectInfo project, StackRules rules,
            Draft draft, List<RuleDecision> decisions) {
        String suggested = rec.runtimeVersion();
        if (suggested == null) {
            return;
        }
        if (!rules.supportedVersions().contains(suggested)) {
            decisions.add(RuleDecision.reject("runtimeVersion", suggested,
                    "Not a supported " + rules.runtimeName() + " version " + rules.supportedVersions()));
        } else if (project.runtimeVersion() != null && !project.runtimeVersion().equals(suggested)) {
            decisions.add(RuleDecision.reject("runtimeVersion", suggested, rules.versionSource()
                    + " declares " + rules.runtimeName() + " " + project.runtimeVersion() + "; detected facts take priority"));
        } else {
            draft.runtimeVersion = suggested;
            decisions.add(RuleDecision.accept("runtimeVersion", suggested, "Supported " + rules.runtimeName() + " version"));
        }
    }

    private static void applyRunTests(AIRecommendation rec, ProjectInfo project, Draft draft,
            List<RuleDecision> decisions) {
        Boolean suggested = rec.runTests();
        if (suggested == null) {
            return;
        }
        if (suggested && !project.hasTests()) {
            decisions.add(RuleDecision.reject("runTests", true, "No tests were detected in the project"));
        } else if (!suggested && project.hasTests()) {
            decisions.add(RuleDecision.reject("runTests", false,
                    "The project has tests; AutoCI keeps them running in CI"));
        } else {
            draft.runTests = suggested;
            decisions.add(RuleDecision.accept("runTests", suggested, "Matches the project"));
        }
    }

    private static void applyCache(AIRecommendation rec, ProjectInfo project, StackRules rules, Draft draft,
            List<RuleDecision> decisions) {
        Boolean suggested = rec.useCache();
        if (suggested == null) {
            return;
        }
        if (suggested && !rules.canCache(project)) {
            decisions.add(RuleDecision.reject("useCache", true,
                    "Caching needs a lock file, which the project does not have"));
        } else {
            draft.cache = suggested;
            decisions.add(RuleDecision.accept("useCache", suggested, "Either choice is safe"));
        }
    }

    private static void applyTestCommand(AIRecommendation rec, StackRules rules, Draft draft,
            List<RuleDecision> decisions) {
        String suggested = rec.testCommand();
        if (suggested == null) {
            return;
        }
        if (!draft.runTests) {
            decisions.add(RuleDecision.reject("testCommand", suggested, "The workflow has no test step"));
        } else if (applyCommand(suggested, "testCommand", rules, decisions)) {
            draft.testCommand = suggested;
        }
    }

    private static void applyBuildCommand(AIRecommendation rec, StackRules rules, Draft draft,
            List<RuleDecision> decisions) {
        String suggested = rec.buildCommand();
        if (suggested != null && applyCommand(suggested, "buildCommand", rules, decisions)) {
            draft.buildCommand = suggested;
        }
    }

    /** Records the decision for a command and returns whether it was accepted. */
    private static boolean applyCommand(String command, String setting, StackRules rules,
            List<RuleDecision> decisions) {
        if (rules.isGeneratableCommand(command)) {
            decisions.add(RuleDecision.accept(setting, command, "An allowed build command"));
            return true;
        }
        decisions.add(RuleDecision.reject(setting, command, rules.commandRule()));
        return false;
    }
}
