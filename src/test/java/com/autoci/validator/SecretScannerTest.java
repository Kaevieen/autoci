package com.autoci.validator;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SecretScannerTest {

    private final SecretScanner scanner = new SecretScanner();

    private ValidationResult scan(String text) {
        Findings findings = new Findings();
        scanner.scan(text, findings);
        return findings.toResult();
    }

    @Test
    void findsTheSharedFormatsAndUrlCredentials() {
        assertThat(scan("key: AIza" + "SyA1234567890abcdefghijklmnopqrstuv").errors()).singleElement()
                .asString().contains("Line 1").contains("Google API key");
        assertThat(scan("x\nrun: git clone https://bot:s3cretpass@example.com/r.git").errors()).singleElement()
                .asString().contains("Line 2").contains("credential in a URL").doesNotContain("s3cretpass");
    }

    @Test
    void acceptsNormalWorkflowContent() {
        assertThat(scan("""
                permissions:
                  id-token: write
                env:
                  TOKEN: ${{ secrets.TOKEN }}
                  GITHUB_TOKEN: ${{ secrets.GITHUB_TOKEN }}
                """).errors()).isEmpty();
    }
}
