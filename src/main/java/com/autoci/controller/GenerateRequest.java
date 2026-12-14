package com.autoci.controller;

import com.autoci.model.AIRecommendation;

/**
 * Body of POST /api/ci/generate: a project (folder or repository) and optionally
 * the AI recommendation that /api/ai/recommend returned.
 *
 * <p>The recommendation comes from the browser, so it is untrusted, which is fine:
 * the Rules Engine treats every recommendation as untrusted anyway.
 */
public record GenerateRequest(String projectPath, String repository, AIRecommendation recommendation) {
}
