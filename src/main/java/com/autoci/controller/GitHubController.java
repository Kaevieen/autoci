package com.autoci.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.autoci.github.GitHubRepository;
import com.autoci.github.PullRequestResult;
import com.autoci.github.PullRequestService;
import com.autoci.logs.FailureAnalysisService;
import com.autoci.logs.FailureReport;
import com.autoci.monitor.CIJob;
import com.autoci.monitor.CIStatus;
import com.autoci.monitor.CIStatusService;
import com.autoci.scanner.InvalidProjectPathException;

/**
 * GitHub endpoints: CI status (read-only) and the pull request, which is
 * created only when the user clicks "Create pull request" after reviewing the YAML.
 */
@RestController
@RequestMapping("/api/github")
public class GitHubController {

    private final PullRequestService pullRequestService;
    private final CIStatusService ciStatusService;
    private final FailureAnalysisService failureAnalysisService;

    public GitHubController(PullRequestService pullRequestService, CIStatusService ciStatusService,
            FailureAnalysisService failureAnalysisService) {
        this.pullRequestService = pullRequestService;
        this.ciStatusService = ciStatusService;
        this.failureAnalysisService = failureAnalysisService;
    }

    /** Why a job failed, from its log (needs GITHUB_TOKEN: GitHub serves no logs anonymously). */
    @GetMapping("/jobs/{jobId}/failure")
    public FailureReport jobFailure(@PathVariable long jobId, @RequestParam String repository) {
        GitHubRepository repo = parse(repository);
        return failureAnalysisService.analyzeJob(repo, positive(jobId, "job"));
    }

    /** The newest GitHub Actions runs of a repository. */
    @GetMapping("/runs")
    public CIStatus runs(@RequestParam String repository) {
        return ciStatusService.status(parse(repository));
    }

    /** The jobs of one run, with their failed steps. */
    @GetMapping("/runs/{runId}/jobs")
    public List<CIJob> jobs(@PathVariable long runId, @RequestParam String repository) {
        return ciStatusService.jobs(parse(repository), positive(runId, "run"));
    }

    @PostMapping("/pull-request")
    public PullRequestResult createPullRequest(@RequestBody PullRequestRequest request) {
        if (request.content() != null && request.content().length() > CIController.MAX_WORKFLOW_CHARS) {
            throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE, "Workflow is too large");
        }
        return pullRequestService.propose(parse(request.repository()), request.content());
    }

    private static long positive(long id, String what) {
        if (id <= 0) {
            throw new InvalidProjectPathException("Invalid " + what + " id");
        }
        return id;
    }

    private static GitHubRepository parse(String repository) {
        try {
            return GitHubRepository.parse(repository);
        } catch (IllegalArgumentException e) {
            throw new InvalidProjectPathException(e.getMessage());
        }
    }
}
