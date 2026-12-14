package com.autoci.generator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

class TemplateRendererTest {

    private static final String TEMPLATE = "github-actions/java-maven.yml";

    private final TemplateRenderer renderer = new TemplateRenderer();

    private static Map<String, Object> fullValues() {
        Map<String, Object> values = new HashMap<>();
        values.put("workflowName", "Java CI");
        values.put("branch", "main");
        values.put("onPush", true);
        values.put("onPullRequest", true);
        values.put("javaVersion", "21");
        values.put("mavenCache", true);
        values.put("runTests", true);
        values.put("testCommand", "mvn -B test");
        values.put("buildCommand", "mvn -B package -DskipTests");
        return values;
    }

    private static String expected(String name) throws IOException {
        return new ClassPathResource("expected/" + name)
                .getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void rendersFullWorkflowExactly() throws IOException {
        assertThat(renderer.render(TEMPLATE, fullValues()))
                .isEqualTo(expected("java-maven-full.yml"));
    }

    @Test
    void sameInputGivesSameOutput() {
        assertThat(renderer.render(TEMPLATE, fullValues()))
                .isEqualTo(renderer.render(TEMPLATE, fullValues()));
    }

    @Test
    void optionalSectionsCanBeTurnedOff() {
        Map<String, Object> values = fullValues();
        values.put("onPullRequest", false);
        values.put("mavenCache", false);
        values.put("runTests", false);

        String yaml = renderer.render(TEMPLATE, values);

        assertThat(yaml)
                .contains("push:")
                .doesNotContain("pull_request:")
                .doesNotContain("cache: maven")
                .doesNotContain("name: Test");
    }

    @Test
    void doesNotHtmlEscapeCommands() {
        Map<String, Object> values = fullValues();
        values.put("buildCommand", "mvn -B package && echo \"done\"");

        assertThat(renderer.render(TEMPLATE, values))
                .contains("run: mvn -B package && echo \"done\"");
    }

    @Test
    void missingVariableFailsLoudly() {
        Map<String, Object> values = fullValues();
        values.remove("javaVersion");

        assertThatThrownBy(() -> renderer.render(TEMPLATE, values))
                .isInstanceOf(TemplateRenderException.class)
                .hasMessageContaining("javaVersion");
    }

    @Test
    void missingTemplateFailsLoudly() {
        assertThatThrownBy(() -> renderer.render("nope.yml", fullValues()))
                .isInstanceOf(TemplateRenderException.class)
                .hasMessageContaining("Template not found");
    }
}
