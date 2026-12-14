package com.autoci.controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.autoci.model.ProjectInfo;
import com.autoci.scanner.ProjectScanner;

/** Project analysis: what did the scanner detect? */
@RestController
@RequestMapping("/api/projects")
public class ProjectController {

    private final ProjectScanner scanner;

    public ProjectController(ProjectScanner scanner) {
        this.scanner = scanner;
    }

    @PostMapping("/analyze")
    public ProjectInfo analyze(@RequestBody ProjectRequest request) {
        return scanner.scan(request.toPath());
    }
}
