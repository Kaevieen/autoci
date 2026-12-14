package com.autoci.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.autoci.ai.AIResponseException;
import com.autoci.ai.AIUnavailableException;
import com.autoci.github.GitHubException;
import com.autoci.model.UnsupportedProjectException;
import com.autoci.scanner.InvalidProjectPathException;

/**
 * Turns known errors into clear HTTP responses (RFC 9457 "problem details" JSON).
 * Anything else becomes a plain 500 without internal details.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(InvalidProjectPathException.class)
    public ProblemDetail invalidPath(InvalidProjectPathException e) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid project path", e.getMessage());
    }

    @ExceptionHandler(UnsupportedProjectException.class)
    public ProblemDetail unsupportedProject(UnsupportedProjectException e) {
        return problem(HttpStatus.UNPROCESSABLE_CONTENT, "Unsupported project", e.getMessage());
    }

    /** 503: AI is turned off or the provider can't be reached. */
    @ExceptionHandler(AIUnavailableException.class)
    public ProblemDetail aiUnavailable(AIUnavailableException e) {
        log.warn("AI unavailable: {}", e.getMessage());
        return problem(HttpStatus.SERVICE_UNAVAILABLE, "AI unavailable", e.getMessage());
    }

    /** 502: the provider answered, but with something unusable. */
    @ExceptionHandler(AIResponseException.class)
    public ProblemDetail badAIResponse(AIResponseException e) {
        log.warn("Unusable AI answer: {}", e.getMessage());
        return problem(HttpStatus.BAD_GATEWAY, "Unusable AI answer", e.getMessage());
    }

    /** GitHub problems carry the status to answer with (404 not found, 409 conflict, 502 GitHub error...). */
    @ExceptionHandler(GitHubException.class)
    public ProblemDetail gitHub(GitHubException e) {
        log.warn("GitHub: {}", e.getMessage());
        return problem(e.status(), "GitHub", e.getMessage());
    }

    private static ProblemDetail problem(HttpStatus status, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        return problem;
    }
}
