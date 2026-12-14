package com.autoci.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.autoci.model.UnsupportedProjectException;
import com.autoci.scanner.InvalidProjectPathException;

/**
 * Turns known errors into clear HTTP responses (RFC 9457 "problem details" JSON).
 * Anything else becomes a plain 500 without internal details.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(InvalidProjectPathException.class)
    public ProblemDetail invalidPath(InvalidProjectPathException e) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid project path", e.getMessage());
    }

    @ExceptionHandler(UnsupportedProjectException.class)
    public ProblemDetail unsupportedProject(UnsupportedProjectException e) {
        return problem(HttpStatus.UNPROCESSABLE_CONTENT, "Unsupported project", e.getMessage());
    }

    private static ProblemDetail problem(HttpStatus status, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        return problem;
    }
}
