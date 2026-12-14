package com.autoci.validator;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import com.autoci.security.SecretPatterns;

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

    /** The shared formats, plus hard-coded values like "password: hunter2hunter2". */
    private static final List<SecretPattern> PATTERNS = patterns();

    private static List<SecretPattern> patterns() {
        List<SecretPattern> patterns = new ArrayList<>();
        SecretPatterns.TOKENS.forEach(kind -> patterns.add(new SecretPattern(kind.name(), kind.pattern())));
        patterns.add(new SecretPattern("credential in a URL", SecretPatterns.URL_CREDENTIALS));
        patterns.add(new SecretPattern("hard-coded password or key", SecretPatterns.assignment(8)));
        return List.copyOf(patterns);
    }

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
