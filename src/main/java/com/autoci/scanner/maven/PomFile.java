package com.autoci.scanner.maven;

import java.util.List;
import java.util.Map;

/**
 * The parts of a pom.xml that AutoCI cares about.
 *
 * @param parentGroupId  groupId of the &lt;parent&gt;, or null if there is none
 * @param properties     the &lt;properties&gt; section
 * @param dependencies   direct &lt;dependencies&gt; (not dependencyManagement)
 * @param compilerRelease &lt;release&gt; or &lt;source&gt; from maven-compiler-plugin, or null
 */
public record PomFile(
        String parentGroupId,
        Map<String, String> properties,
        List<MavenDependency> dependencies,
        String compilerRelease) {

    public PomFile {
        properties = Map.copyOf(properties);
        dependencies = List.copyOf(dependencies);
    }
}
