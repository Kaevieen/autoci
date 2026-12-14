package com.autoci.scanner.maven;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PomReaderTest {

    @TempDir
    Path root;

    private final PomReader reader = new PomReader();

    private Path pom(String xml) throws IOException {
        return Files.writeString(root.resolve("pom.xml"), xml);
    }

    @Test
    void readsDirectDependenciesButNotDependencyManagement() throws IOException {
        PomFile pom = reader.read(pom("""
                <project>
                  <dependencyManagement><dependencies><dependency>
                    <groupId>managed</groupId><artifactId>only</artifactId>
                  </dependency></dependencies></dependencyManagement>
                  <dependencies><dependency>
                    <groupId>org.junit.jupiter</groupId><artifactId>junit-jupiter</artifactId>
                  </dependency></dependencies>
                </project>
                """));

        assertThat(pom.dependencies())
                .containsExactly(new MavenDependency("org.junit.jupiter", "junit-jupiter"));
    }

    @Test
    void rejectsMalformedXml() throws IOException {
        Path path = pom("not xml at all");

        assertThatThrownBy(() -> reader.read(path)).isInstanceOf(PomParseException.class);
    }

    @Test
    void blocksXxeAttack() throws IOException {
        Path secret = Files.writeString(root.resolve("secret.txt"), "TOP-SECRET");
        Path path = pom("""
                <?xml version="1.0"?>
                <!DOCTYPE project [ <!ENTITY xxe SYSTEM "%s"> ]>
                <project><properties><leak>&xxe;</leak></properties></project>
                """.formatted(secret.toUri()));

        assertThatThrownBy(() -> reader.read(path)).isInstanceOf(PomParseException.class);
    }
}
