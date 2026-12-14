package com.autoci.controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.autoci.model.ProjectInfo;
import com.autoci.scanner.ProjectScanner;
import com.autoci.service.ProjectLocator;
import com.autoci.service.ProjectWorkspace;

/** Project analysis: what did the scanner detect? */
@RestController
@RequestMapping("/api/projects")
public class ProjectController {

    private final ProjectScanner scanner;
    private final ProjectLocator locator;

    public ProjectController(ProjectScanner scanner, ProjectLocator locator) {
        this.scanner = scanner;
        this.locator = locator;
    }

    @PostMapping("/analyze")
    public ProjectInfo analyze(@RequestBody ProjectRequest request) {
        try (ProjectWorkspace workspace = locator.open(request.projectPath(), request.repository())) {
            return scanner.scan(workspace.path());
        }
    }
}
