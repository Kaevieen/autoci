package com.autoci.controller;

import java.nio.file.Path;

import com.autoci.model.AIRecommendation;

/**
 * Body of POST /api/ci/generate.
 *
 * <p>{@code recommendation} is optional: usually the one /api/ai/recommend returned.
 * It comes from the browser, so it is untrusted, which is fine: the Rules Engine
 * treats every recommendation as untrusted anyway.
 */
public record GenerateRequest(String projectPath, AIRecommendation recommendation) {

    public Path toPath() {
        return new ProjectRequest(projectPath).toPath();
    }
}
