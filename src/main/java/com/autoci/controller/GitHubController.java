package com.autoci.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.autoci.github.GitHubRepository;
import com.autoci.github.PullRequestResult;
import com.autoci.github.PullRequestService;
import com.autoci.scanner.InvalidProjectPathException;

/** Changes on GitHub. Called only when the user clicks "Create pull request" after reviewing the YAML. */
@RestController
@RequestMapping("/api/github")
public class GitHubController {

    private final PullRequestService pullRequestService;

    public GitHubController(PullRequestService pullRequestService) {
        this.pullRequestService = pullRequestService;
    }

    @PostMapping("/pull-request")
    public PullRequestResult createPullRequest(@RequestBody PullRequestRequest request) {
        if (request.content() != null && request.content().length() > CIController.MAX_WORKFLOW_CHARS) {
            throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE, "Workflow is too large");
        }
        GitHubRepository repo;
        try {
            repo = GitHubRepository.parse(request.repository());
        } catch (IllegalArgumentException e) {
            throw new InvalidProjectPathException(e.getMessage());
        }
        return pullRequestService.propose(repo, request.content());
    }
}
