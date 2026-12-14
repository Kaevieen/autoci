package com.autoci.security;

import java.util.List;
import java.util.regex.Pattern;

/**
 * The one list of credential formats AutoCI knows. Used by both the validator
 * (to reject secrets in a workflow) and the redactor (to mask them in logs and
 * AI prompts), so the two can never disagree about what a secret looks like.
 */
public final class SecretPatterns {

    /** A recognizable credential format. */
    public record SecretKind(String name, Pattern pattern) {
    }

    public static final List<SecretKind> TOKENS = List.of(
            new SecretKind("GitHub token", Pattern.compile("\\b(gh[pousr]_[A-Za-z0-9]{20,}|github_pat_[A-Za-z0-9_]{20,})")),
            new SecretKind("AWS access key", Pattern.compile("\\b(AKIA|ASIA)[0-9A-Z]{16}\\b")),
            new SecretKind("Google API key", Pattern.compile("\\bAIza[0-9A-Za-z_-]{35}")),
            new SecretKind("API key", Pattern.compile("\\b(sk|gsk|xox[abprs])[-_][A-Za-z0-9_-]{16,}")),
            new SecretKind("JSON Web Token", Pattern.compile("\\beyJ[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}")),
            new SecretKind("private key", Pattern.compile("-----BEGIN [A-Z ]*PRIVATE KEY-----")));

    /** A whole private key block, even when its END line is missing (cut-off log). */
    public static final Pattern PRIVATE_KEY_BLOCK =
            Pattern.compile("-----BEGIN [A-Z ]*PRIVATE KEY-----.*?(-----END [A-Z ]*PRIVATE KEY-----|\\z)", Pattern.DOTALL);

    /** https://user:password@host */
    public static final Pattern URL_CREDENTIALS = Pattern.compile("(?i)\\b([a-z][a-z0-9+.-]*://)[^/\\s:@]+:[^/\\s@]+@");

    /** Authorization header values. */
    public static final Pattern AUTH_HEADER = Pattern.compile("(?i)\\b(bearer|basic)\\s+[A-Za-z0-9._~+/=-]{8,}");

    private SecretPatterns() {
    }

    /**
     * {@code name = value} where the name suggests a credential, e.g. DB_PASSWORD=...,
     * "apiKey": "...". Group 1 is everything before the value. Values that are already
     * masked (***) or a GitHub expression (${{ secrets.X }}) are not matched.
     *
     * @param minValueLength shorter values are ignored (the validator uses a higher bar
     *                       to avoid flagging e.g. "id-token: write")
     */
    public static Pattern assignment(int minValueLength) {
        return Pattern.compile("(?i)([\\w.-]*(?:password|passwd|pwd|secret|token|api[_-]?key|access[_-]?key|"
                + "credentials?)[\\w.-]*['\"]?\\s*[:=]\\s*['\"]?)(?!\\*{3})(?!\\$\\{\\{)[^\\s'\",;]{" + minValueLength + ",}");
    }
}
