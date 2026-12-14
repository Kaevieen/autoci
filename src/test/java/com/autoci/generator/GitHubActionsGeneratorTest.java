package com.autoci.generator;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import com.autoci.model.CIConfiguration;
import com.autoci.model.Trigger;

class GitHubActionsGeneratorTest {

    private final CIGenerator generator = new GitHubActionsGenerator(new TemplateRenderer());

    private static CIConfiguration fullConfig() {
        return new CIConfiguration("Java CI", "main", Set.of(Trigger.PUSH, Trigger.PULL_REQUEST),
                "21", true, true, "mvn -B test", "mvn -B package -DskipTests");
    }

    @Test
    void generatesTheExpectedWorkflow() throws IOException {
        GeneratedFile file = generator.generate(fullConfig());

        String expected = new ClassPathResource("expected/java-maven-full.yml")
                .getContentAsString(StandardCharsets.UTF_8);
        assertThat(file.path()).isEqualTo(".github/workflows/ci.yml");
        assertThat(file.content()).isEqualTo(expected);
    }

    @Test
    void onlyEnabledTriggersAppear() {
        CIConfiguration config = new CIConfiguration("Java CI", "develop", Set.of(Trigger.PULL_REQUEST),
                "17", false, false, "mvn -B test", "mvn -B package");

        String yaml = generator.generate(config).content();

        assertThat(yaml)
                .doesNotContain("push:")
                .contains("pull_request:")
                .contains("branches: [ \"develop\" ]")
                .contains("java-version: '17'")
                .doesNotContain("cache: maven")
                .doesNotContain("name: Test");
    }

    @Test
    void sameConfigurationGivesSameFile() {
        assertThat(generator.generate(fullConfig())).isEqualTo(generator.generate(fullConfig()));
    }
}
