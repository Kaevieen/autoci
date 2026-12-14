package com.autoci.generator;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import com.autoci.model.CIConfiguration;
import com.autoci.model.Stack;
import com.autoci.model.Trigger;

class GitHubActionsGeneratorTest {

    private final CIGenerator generator = new GitHubActionsGenerator(new TemplateRenderer());

    private static CIConfiguration fullConfig() {
        return new CIConfiguration(Stack.JAVA_MAVEN, "Java CI", "main", Set.of(Trigger.PUSH, Trigger.PULL_REQUEST),
                "21", true, null, true, "mvn -B test", "mvn -B package -DskipTests");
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
        CIConfiguration config = new CIConfiguration(Stack.JAVA_MAVEN, "Java CI", "develop", Set.of(Trigger.PULL_REQUEST),
                "17", false, null, false, "mvn -B test", "mvn -B package");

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

    @Test
    void generatesTheNodeWorkflow() throws IOException {
        CIConfiguration config = new CIConfiguration(Stack.NODE_NPM, "Node.js CI", "main",
                Set.of(Trigger.PUSH, Trigger.PULL_REQUEST), "22", true, "npm ci", true, "npm test",
                "npm run build --if-present");

        String expected = new ClassPathResource("expected/node-npm-full.yml").getContentAsString(StandardCharsets.UTF_8);
        assertThat(generator.generate(config).content()).isEqualTo(expected);
    }

    @Test
    void nodeWithoutCacheOrTests() {
        CIConfiguration config = new CIConfiguration(Stack.NODE_NPM, "Node.js CI", "main", Set.of(Trigger.PUSH),
                "24", false, "npm install", false, "npm test", "npm run build --if-present");

        assertThat(generator.generate(config).content())
                .contains("node-version: '24'")
                .contains("run: npm install")
                .doesNotContain("cache:")
                .doesNotContain("name: Test");
    }
}
