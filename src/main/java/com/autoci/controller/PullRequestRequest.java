package com.autoci.controller;

/**
 * Body of POST /api/github/pull-request.
 *
 * @param repository "owner/name"
 * @param content    the exact workflow YAML the user reviewed and approved
 */
public record PullRequestRequest(String repository, String content) {
}
