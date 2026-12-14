package com.autoci.scanner.maven;

/** A dependency declared in a pom.xml, identified by its group and artifact. */
public record MavenDependency(String groupId, String artifactId) {
}
