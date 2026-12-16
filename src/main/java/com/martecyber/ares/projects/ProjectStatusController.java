package com.martecyber.ares.projects;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Projects")
@RestController
@RequestMapping("/api/v1/project-statuses")
public class ProjectStatusController {

    private final ProjectStatusRepository repo;

    public ProjectStatusController(ProjectStatusRepository repo) {
        this.repo = repo;
    }

    @Operation(summary = "List project status", operationId = "listProjectStatus")
    @GetMapping
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<ProjectStatusResponse> list() {
        return repo.findAll().stream().map(ProjectStatusResponse::of).toList();
    }
}
