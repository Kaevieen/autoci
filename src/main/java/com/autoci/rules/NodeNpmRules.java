package com.autoci.rules;

import java.util.List;
import java.util.Set;

import com.autoci.model.CIConfiguration;
import com.autoci.model.ProjectInfo;
import com.autoci.model.Stack;
import com.autoci.model.Trigger;

/** Node.js + npm. */
final class NodeNpmRules implements StackRules {

    static final NodeNpmRules INSTANCE = new NodeNpmRules();
    static final String DEFAULT_VERSION = "24";
    static final String LOCK_FILE = "package-lock.json";

    private NodeNpmRules() {
    }

    @Override
    public Stack stack() {
        return Stack.NODE_NPM;
    }

    /**
     * "npm ci" installs exactly what the lock file says, but fails without one;
     * "npm run build --if-present" builds only if the project has a build script.
     */
    @Override
    public CIConfiguration defaults(ProjectInfo project) {
        boolean lockFile = canCache(project);
        return new CIConfiguration(Stack.NODE_NPM, "Node.js CI", "main", Set.of(Trigger.PUSH, Trigger.PULL_REQUEST),
                project.runtimeVersion() != null ? project.runtimeVersion() : DEFAULT_VERSION,
                lockFile, lockFile ? "npm ci" : "npm install",
                project.hasTests(), "npm test", "npm run build --if-present");
    }

    @Override
    public String runtimeName() {
        return "Node.js";
    }

    @Override
    public List<String> supportedVersions() {
        return CIPolicy.SUPPORTED_NODE_VERSIONS;
    }

    @Override
    public String versionSource() {
        return "package.json";
    }

    @Override
    public boolean isGeneratableCommand(String command) {
        return CIPolicy.isNpmCommand(command);
    }

    @Override
    public String commandRule() {
        return "Only a single npm command is allowed (ci, install, test or run <script>; no &&, ;, |, $ or line breaks)";
    }

    /** setup-node's npm cache needs a lock file, and fails the job without one. */
    @Override
    public boolean canCache(ProjectInfo project) {
        return project.detectedFiles().contains(LOCK_FILE);
    }

    @Override
    public String template() {
        return "github-actions/node-npm.yml";
    }
}
