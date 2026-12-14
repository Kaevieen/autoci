package com.autoci.rules;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import com.autoci.model.FailureExplanation;
import com.autoci.model.SuggestedFix;

/**
 * AutoCI's own check of the AI's suggested fixes. It cannot make a suggestion
 * right, but it can point out the ones that hide a problem or add a risk, so the
 * user sees a warning next to them. Deterministic: same text, same warnings.
 */
@Component
public class FixReviewer {

    private record Risk(Pattern pattern, String warning) {
    }

    private static final List<Risk> RISKS = List.of(
            new Risk(Pattern.compile("-DskipTests|-Dmaven\\.test\\.skip|maven\\.test\\.failure\\.ignore|testFailureIgnore"
                    + "|@Disabled|@Ignore\\b"), "Skips or disables tests: this hides the failure instead of fixing it"),
            new Risk(Pattern.compile("continue-on-error:\\s*true"), "Makes CI ignore the failure"),
            new Risk(Pattern.compile("(curl|wget)\\b[^\\n|]*\\|\\s*(sudo\\s+)?(ba|z)?sh\\b"),
                    "Runs a downloaded script without checking it"),
            new Risk(Pattern.compile("\\bsudo\\b"), "Runs a command with administrator rights"),
            new Risk(Pattern.compile("\\brm\\s+-[a-zA-Z]*r[a-zA-Z]*f|\\brm\\s+-[a-zA-Z]*f[a-zA-Z]*r"), "Deletes files recursively"),
            new Risk(Pattern.compile("chmod\\s+(-R\\s+)?[0-7]?777"), "Gives everyone full access to files"),
            new Risk(Pattern.compile("(echo|print|cat)\\b[^\\n]*secrets\\."), "Could print a secret into the CI log"),
            new Risk(Pattern.compile("pull_request_target"), "Gives untrusted pull requests access to secrets"),
            new Risk(Pattern.compile("permissions:\\s*write-all|contents:\\s*write"), "Gives the workflow write access"),
            new Risk(Pattern.compile("git\\s+push\\s+[^\\n]*(--force|-f\\b)"), "Rewrites Git history"));

    /** Returns the explanation with AutoCI's warnings attached to each fix. */
    public FailureExplanation review(FailureExplanation explanation) {
        List<SuggestedFix> reviewed = explanation.fixes().stream()
                .map(fix -> fix.withWarnings(warningsFor(fix.title() + "\n" + fix.details())))
                .toList();
        return new FailureExplanation(explanation.summary(), explanation.likelyCause(),
                explanation.confidence(), reviewed);
    }

    static List<String> warningsFor(String text) {
        List<String> warnings = new ArrayList<>();
        for (Risk risk : RISKS) {
            if (risk.pattern().matcher(text).find()) {
                warnings.add(risk.warning());
            }
        }
        return warnings;
    }
}
