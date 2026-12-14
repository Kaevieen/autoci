package com.autoci.rules;

/**
 * What the Rules Engine did with one AI suggestion.
 *
 * @param setting   which setting, e.g. "runtimeVersion"
 * @param suggested what the AI suggested, as text
 * @param accepted  whether it is used in the generated CI
 * @param reason    why, in words the user can read
 */
public record RuleDecision(String setting, String suggested, boolean accepted, String reason) {

    static RuleDecision accept(String setting, Object suggested, String reason) {
        return new RuleDecision(setting, String.valueOf(suggested), true, reason);
    }

    static RuleDecision reject(String setting, Object suggested, String reason) {
        return new RuleDecision(setting, String.valueOf(suggested), false, reason);
    }
}
