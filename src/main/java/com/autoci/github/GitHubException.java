package com.autoci.github;

import org.springframework.http.HttpStatus;

/** A GitHub problem, with the HTTP status AutoCI's own API should answer with. */
public class GitHubException extends RuntimeException {

    private final HttpStatus status;

    public GitHubException(HttpStatus status, String message) {
        this(status, message, null);
    }

    public GitHubException(HttpStatus status, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
    }

    public HttpStatus status() {
        return status;
    }
}
