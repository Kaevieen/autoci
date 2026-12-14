package com.autoci.security;

import java.util.List;
import java.util.regex.Matcher;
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

    private static final List<Rule> RULES = List.of(
            // Whole private key blocks, even when the END line is missing (cut-off log).
            new Rule(Pattern.compile("-----BEGIN [A-Z ]*PRIVATE KEY-----.*?(-----END [A-Z ]*PRIVATE KEY-----|\\z)",
                    Pattern.DOTALL), "[REDACTED PRIVATE KEY]"),
            new Rule(Pattern.compile("\\b(gh[pousr]_[A-Za-z0-9]{20,}|github_pat_[A-Za-z0-9_]{20,})"), MASK),
            new Rule(Pattern.compile("\\b(AKIA|ASIA)[0-9A-Z]{16}\\b"), MASK),
            new Rule(Pattern.compile("\\bAIza[0-9A-Za-z_-]{35}"), MASK),
            new Rule(Pattern.compile("\\b(sk|gsk|xox[abprs])[-_][A-Za-z0-9_-]{16,}"), MASK),
            new Rule(Pattern.compile("\\beyJ[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}"), MASK),
            // https://user:password@host
            new Rule(Pattern.compile("(?i)\\b([a-z][a-z0-9+.-]*://)[^/\\s:@]+:[^/\\s@]+@"), "$1" + MASK + "@"),
            new Rule(Pattern.compile("(?i)\\b(bearer|basic)\\s+[A-Za-z0-9._~+/=-]{8,}"), "$1 " + MASK),
            // password=..., "apiKey": "...", AWS_SECRET_ACCESS_KEY: ...
            new Rule(Pattern.compile("(?i)([\\w.-]*(?:password|passwd|pwd|secret|token|api[_-]?key|access[_-]?key|"
                    + "credentials?)[\\w.-]*['\"]?\\s*[:=]\\s*['\"]?)(?!\\*{3})[^\\s'\",;]{4,}"), "$1" + MASK));

    public String redact(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        String result = text;
        for (Rule rule : RULES) {
            Matcher matcher = rule.pattern().matcher(result);
            result = matcher.replaceAll(rule.replacement());
        }
        return result;
    }
}
