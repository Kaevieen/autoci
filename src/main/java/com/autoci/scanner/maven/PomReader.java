package com.autoci.scanner.maven;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import org.springframework.stereotype.Component;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.SAXException;

/**
 * Parses pom.xml with the JDK's built-in XML parser (no extra dependency).
 *
 * <p>The parser is hardened against XXE attacks: a malicious pom.xml cannot
 * make AutoCI read local files or call URLs.
 */
@Component
public class PomReader {

    public PomFile read(Path pomPath) {
        try (InputStream in = Files.newInputStream(pomPath)) {
            Element project = newSecureBuilder().parse(in).getDocumentElement();
            return new PomFile(
                    readParentGroupId(project),
                    readProperties(project),
                    readDependencies(project),
                    readCompilerRelease(project));
        } catch (IOException | SAXException | ParserConfigurationException e) {
            throw new PomParseException("Could not parse " + pomPath.getFileName(), e);
        }
    }

    private static DocumentBuilder newSecureBuilder() throws ParserConfigurationException {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        return factory.newDocumentBuilder();
    }

    private static String readParentGroupId(Element project) {
        Element parent = child(project, "parent");
        return parent == null ? null : childText(parent, "groupId");
    }

    private static Map<String, String> readProperties(Element project) {
        Map<String, String> properties = new HashMap<>();
        Element section = child(project, "properties");
        if (section != null) {
            for (Element property : children(section)) {
                properties.put(property.getNodeName(), property.getTextContent().trim());
            }
        }
        return properties;
    }

    private static List<MavenDependency> readDependencies(Element project) {
        List<MavenDependency> dependencies = new ArrayList<>();
        Element section = child(project, "dependencies");
        if (section != null) {
            for (Element dependency : children(section)) {
                dependencies.add(new MavenDependency(
                        childText(dependency, "groupId"), childText(dependency, "artifactId")));
            }
        }
        return dependencies;
    }

    private static String readCompilerRelease(Element project) {
        Element plugins = child(child(project, "build"), "plugins");
        for (Element plugin : children(plugins)) {
            if ("maven-compiler-plugin".equals(childText(plugin, "artifactId"))) {
                Element config = child(plugin, "configuration");
                String release = childText(config, "release");
                return release != null ? release : childText(config, "source");
            }
        }
        return null;
    }

    // --- small DOM helpers (null-safe so callers stay simple) ---

    private static List<Element> children(Element parent) {
        List<Element> result = new ArrayList<>();
        if (parent == null) {
            return result;
        }
        for (Node n = parent.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (n instanceof Element e) {
                result.add(e);
            }
        }
        return result;
    }

    private static Element child(Element parent, String name) {
        return children(parent).stream()
                .filter(e -> name.equals(e.getNodeName()))
                .findFirst()
                .orElse(null);
    }

    private static String childText(Element parent, String name) {
        Element element = child(parent, name);
        return element == null ? null : element.getTextContent().trim();
    }
}
