package com.autoci.security;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

/**
 * Masks credentials in text before it is shown, stored or sent anywhere (for
 * example to an AI provider). It errs on the side of masking too much: a
 * masked non-secret costs little, a leaked secret costs a lot.
 */
@Component
public class SecretRedactor {

    public static final String MASK = "****";

    private record Rule(Pattern pattern, String replacement) {
    }

    private static final List<Rule> RULES = rules();

    public String redact(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        String result = text;
        for (Rule rule : RULES) {
            result = rule.pattern().matcher(result).replaceAll(rule.replacement());
        }
        return result;
    }

    private static List<Rule> rules() {
        List<Rule> rules = new ArrayList<>();
        // The whole key block first, so its lines are not masked piece by piece.
        rules.add(new Rule(SecretPatterns.PRIVATE_KEY_BLOCK, "[REDACTED PRIVATE KEY]"));
        SecretPatterns.TOKENS.forEach(kind -> rules.add(new Rule(kind.pattern(), MASK)));
        rules.add(new Rule(SecretPatterns.URL_CREDENTIALS, "$1" + MASK + "@"));
        rules.add(new Rule(SecretPatterns.AUTH_HEADER, "$1 " + MASK));
        rules.add(new Rule(SecretPatterns.assignment(4), "$1" + MASK));
        return List.copyOf(rules);
    }
}
