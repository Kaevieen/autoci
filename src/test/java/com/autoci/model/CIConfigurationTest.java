package com.autoci.model;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Set;

import org.junit.jupiter.api.Test;

class CIConfigurationTest {

    @Test
    void requiresAtLeastOneTrigger() {
        assertThatThrownBy(() -> new CIConfiguration(Stack.JAVA_MAVEN, "CI", "main", Set.of(), "21",
                true, null, true, "mvn test", "mvn package"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("trigger");
    }

    @Test
    void requiresAStack() {
        assertThatThrownBy(() -> new CIConfiguration(null, "CI", "main", Set.of(Trigger.PUSH), "21",
                true, null, true, "mvn test", "mvn package"))
                .isInstanceOf(NullPointerException.class);
    }
}
