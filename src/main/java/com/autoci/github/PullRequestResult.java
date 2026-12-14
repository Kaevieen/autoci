package com.autoci.github;

/**
 * @param url    the pull request's page on GitHub
 * @param branch the new branch holding the workflow
 */
public record PullRequestResult(String url, String branch) {
}
