package com.autoci.generator;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import com.samskivert.mustache.Mustache;
import com.samskivert.mustache.MustacheException;
import com.samskivert.mustache.Template;

/**
 * Fills a Mustache template from src/main/resources/templates with values.
 *
 * <p>Deterministic: the same template and values always give the same text.
 */
@Component
public class TemplateRenderer {

    private static final String TEMPLATE_ROOT = "templates/";

    /**
     * HTML escaping is off because we produce YAML, not HTML.
     * Missing variables cause an error instead of silently rendering as blank.
     */
    private final Mustache.Compiler compiler = Mustache.compiler()
            .escapeHTML(false)
            .strictSections(true);

    public String render(String templatePath, Map<String, Object> values) {
        Template template = load(templatePath);
        try {
            return template.execute(values);
        } catch (MustacheException e) {
            throw new TemplateRenderException(
                    "Could not render " + templatePath + ": " + e.getMessage(), e);
        }
    }

    private Template load(String templatePath) {
        ClassPathResource resource = new ClassPathResource(TEMPLATE_ROOT + templatePath);
        try (InputStream in = resource.getInputStream();
             Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            return compiler.compile(reader);
        } catch (IOException e) {
            throw new TemplateRenderException("Template not found: " + templatePath, e);
        }
    }
}
