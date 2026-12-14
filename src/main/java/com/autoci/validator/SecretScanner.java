package com.autoci.validator;

import java.util.List;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

/**
 * Looks for credentials pasted into the file by mistake.
 *
 * <p>Works on the raw text, so it runs even when the YAML does not parse.
 * Reports only the line number: repeating the secret in a message would leak it again.
 */
@Component
public class SecretScanner {

    private record SecretPattern(String kind, Pattern pattern) {
    }

    private static final List<SecretPattern> PATTERNS = List.of(
            new SecretPattern("GitHub token", Pattern.compile("\\b(gh[pousr]_[A-Za-z0-9]{36,}|github_pat_[A-Za-z0-9_]{22,})")),
            new SecretPattern("AWS access key", Pattern.compile("\\bAKIA[0-9A-Z]{16}\\b")),
            new SecretPattern("private key", Pattern.compile("-----BEGIN [A-Z ]*PRIVATE KEY-----")),
            // e.g. "password: hunter2hunter2", but not "token: ${{ secrets.TOKEN }}"
            new SecretPattern("hard-coded password or key", Pattern.compile(
                    "(?i)(password|passwd|secret|token|api[_-]?key)\\s*[:=]\\s*['\"]?(?!\\$\\{\\{)[^\\s'\"]{8,}")));

    public void scan(String text, Findings findings) {
        String[] lines = text.split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            for (SecretPattern secret : PATTERNS) {
                if (secret.pattern().matcher(lines[i]).find()) {
                    findings.error("Line " + (i + 1) + " looks like it contains a " + secret.kind()
                            + "; store it in GitHub secrets and use ${{ secrets.NAME }}");
                    break;
                }
            }
        }
    }
}
