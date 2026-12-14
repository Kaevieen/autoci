package com.autoci.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.autoci.logs.FailureAnalysisService;
import com.autoci.logs.FailureReport;

/** Failure analysis of a log the user pasted. Works without GitHub or a token. */
@RestController
@RequestMapping("/api/logs")
public class LogController {

    static final int MAX_LOG_CHARS = 5_000_000;

    private final FailureAnalysisService service;

    public LogController(FailureAnalysisService service) {
        this.service = service;
    }

    @PostMapping("/analyze")
    public FailureReport analyze(@RequestBody LogRequest request) {
        if (request.log() == null || request.log().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Paste a CI log to analyze");
        }
        if (request.log().length() > MAX_LOG_CHARS) {
            throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE, "Log is too large (max 5 MB): paste its end");
        }
        return service.analyzeLog(request.log());
    }
}
