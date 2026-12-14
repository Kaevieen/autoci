package com.autoci.rules;

import java.util.List;

import com.autoci.model.CIConfiguration;
import com.autoci.model.ProjectInfo;
import com.autoci.model.Stack;
import com.autoci.model.UnsupportedProjectException;

/**
 * Everything that differs between stacks: safe defaults, allowed versions and
 * commands, and the template. Adding a stack means adding one implementation.
 */
public interface StackRules {

    Stack stack();

    /** Safe defaults built only from scanner facts. */
    CIConfiguration defaults(ProjectInfo project);

    /** For messages: "Java" or "Node.js". */
    String runtimeName();

    List<String> supportedVersions();

    /** The file the runtime version is read from, for messages (e.g. "pom.xml"). */
    String versionSource();

    /** Commands AutoCI may put into a generated workflow. */
    boolean isGeneratableCommand(String command);

    /** Why a command was rejected, in plain words. */
    String commandRule();

    /** Whether dependency caching works for this project. */
    boolean canCache(ProjectInfo project);

    /** Template path under templates/. */
    String template();

    static StackRules of(Stack stack) {
        return switch (stack) {
            case JAVA_MAVEN -> JavaMavenRules.INSTANCE;
            case NODE_NPM -> NodeNpmRules.INSTANCE;
        };
    }

    /** The rules for a project, or UnsupportedProjectException if AutoCI has none. */
    static StackRules forProject(ProjectInfo project) {
        if (project.stack() == null) {
            throw new UnsupportedProjectException("No CI support for "
                    + project.language() + " + " + project.buildTool() + " projects yet");
        }
        return of(project.stack());
    }
}
