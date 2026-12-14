package com.autoci.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SecretRedactorTest {

    private final SecretRedactor redactor = new SecretRedactor();

    @ParameterizedTest
    @ValueSource(strings = {
            "ghp_abcdefghijklmnopqrstuvwxyz0123456789",
            "github_pat_11ABCDEFG0123456789_abcdefghijklmnopqrstuvwxyz",
            "AKIAABCDEFGHIJKLMNOP",
            "AIza" + "SyA1234567890abcdefghijklmnopqrstuv", // split so secret scanners skip this fake key
            "sk-proj-abcdefghijklmnopqrstuvwx",
            "gsk_abcdefghijklmnopqrstuvwx",
            "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.dozjgNryP4J3jVmNHl0w5N_XgL0n3I9PlFUP0THsR8U",
    })
    void masksKnownTokenFormats(String secret) {
        String result = redactor.redact("value " + secret + " end");

        assertThat(result).doesNotContain(secret).contains(SecretRedactor.MASK).startsWith("value ").endsWith(" end");
    }

    @Test
    void masksKeyValuePairsButKeepsTheName() {
        assertThat(redactor.redact("DB_PASSWORD=hunter2hunter2")).isEqualTo("DB_PASSWORD=****");
        assertThat(redactor.redact("\"apiKey\": \"abc123def\"")).isEqualTo("\"apiKey\": \"****\"");
        assertThat(redactor.redact("AWS_SECRET_ACCESS_KEY: wJalrXUtnFEMI/K7MDENG")).isEqualTo("AWS_SECRET_ACCESS_KEY: ****");
    }

    @Test
    void masksCredentialsInUrlsAndHeaders() {
        assertThat(redactor.redact("https://bot:s3cretpass@repo.example.com/x"))
                .isEqualTo("https://****@repo.example.com/x");
        assertThat(redactor.redact("Authorization: Bearer abc.def-ghi_jkl")).isEqualTo("Authorization: Bearer ****");
    }

    @Test
    void masksWholePrivateKeyEvenWhenCutOff() {
        String text = "before\n-----BEGIN RSA PRIVATE KEY-----\nMIIEow\nAAAA\n-----END RSA PRIVATE KEY-----\nafter\n"
                + "-----BEGIN OPENSSH PRIVATE KEY-----\nb3BlbnNzaC1rZXk";

        String result = redactor.redact(text);

        assertThat(result).doesNotContain("MIIEow").doesNotContain("b3BlbnNzaC1rZXk").contains("before\n").contains("after");
    }

    @Test
    void leavesOrdinaryLogLinesAlone() {
        String line = "[INFO] Tests run: 3, Failures: 0, Errors: 0 -- in com.example.TokenParserTest";

        assertThat(redactor.redact(line)).isEqualTo(line);
        assertThat(redactor.redact("GitHub masked: password=***")).isEqualTo("GitHub masked: password=***");
    }
}
