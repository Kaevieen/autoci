package com.autoci.logs;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.autoci.github.GitHubClient;
import com.autoci.github.GitHubException;
import com.autoci.github.GitHubRepository;

/** Finds out why a CI job failed, from a pasted log or from GitHub. */
@Service
public class FailureAnalysisService {

    private static final Logger log = LoggerFactory.getLogger(FailureAnalysisService.class);

    private final FailureLogParser parser;
    private final GitHubClient github;

    public FailureAnalysisService(FailureLogParser parser, GitHubClient github) {
        this.parser = parser;
        this.github = github;
    }

    public FailureReport analyzeLog(String log) {
        return parser.parse(log, false);
    }

    public FailureReport analyzeJob(GitHubRepository repo, long jobId) {
        if (!github.hasToken()) {
            throw new GitHubException(HttpStatus.SERVICE_UNAVAILABLE,
                    "GitHub does not serve CI logs without a token: set GITHUB_TOKEN (Actions: read), "
                            + "or paste the log instead");
        }
        GitHubClient.LogText text = github.jobLog(repo, jobId);
        FailureReport report = parser.parse(text.text(), text.truncated());
        log.info("Job {} of {}: {}", jobId, repo, report.category()); // the log itself is never logged
        return report;
    }
}
