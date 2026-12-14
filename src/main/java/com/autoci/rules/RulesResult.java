package com.autoci.rules;

import java.util.List;

import com.autoci.model.CIConfiguration;

/**
 * The configuration to generate, plus a decision for every AI suggestion.
 *
 * @param configuration always valid: built only from scanner facts and accepted suggestions
 * @param decisions     one per suggestion the AI made; empty when there was no AI input
 */
public record RulesResult(CIConfiguration configuration, List<RuleDecision> decisions) {

    public RulesResult {
        decisions = List.copyOf(decisions);
    }
}
