package com.autoci.validator;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.error.MarkedYAMLException;
import org.yaml.snakeyaml.error.YAMLException;

/**
 * Validates a GitHub Actions workflow file: YAML syntax, then every {@link WorkflowCheck},
 * plus a secret scan of the raw text.
 *
 * <p>Takes text rather than a {@code CIConfiguration}, so it can also check
 * workflows that AutoCI did not generate.
 */
@Component
public class CIValidator {

    private final List<WorkflowCheck> checks;
    private final SecretScanner secretScanner;

    public CIValidator(List<WorkflowCheck> checks, SecretScanner secretScanner) {
        this.checks = List.copyOf(checks);
        this.secretScanner = secretScanner;
    }

    public ValidationResult validate(String yamlText) {
        Findings findings = new Findings();
        if (yamlText == null || yamlText.isBlank()) {
            findings.error("The workflow file is empty");
            return findings.toResult();
        }
        secretScanner.scan(yamlText, findings);

        Map<?, ?> workflow = parse(yamlText, findings);
        if (workflow != null) {
            checks.forEach(check -> check.check(workflow, findings));
        }
        return findings.toResult();
    }

    /** Returns the parsed workflow, or null after recording why it could not be parsed. */
    private static Map<?, ?> parse(String yamlText, Findings findings) {
        // SafeConstructor builds only plain maps, lists and values, never arbitrary Java objects.
        Yaml yaml = new Yaml(new SafeConstructor(new LoaderOptions()));
        try {
            Object document = yaml.load(yamlText);
            if (document instanceof Map<?, ?> map) {
                return map;
            }
            findings.error("A workflow must be a YAML mapping (key: value pairs) at the top level");
        } catch (MarkedYAMLException e) {
            // Line and problem only: the full message quotes file content, which could hold a secret.
            findings.error("Invalid YAML at line " + (e.getProblemMark().getLine() + 1) + ": " + e.getProblem());
        } catch (YAMLException e) {
            findings.error("Invalid YAML");
        }
        return null;
    }
}
