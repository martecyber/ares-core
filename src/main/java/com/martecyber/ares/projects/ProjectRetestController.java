package com.martecyber.ares.projects;

import com.martecyber.ares.common.web.QueryRef;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.martecyber.ares.common.web.ProjectRef;
import com.martecyber.ares.common.PagedResponse;
import com.martecyber.ares.findings.dto.FindingDto;
import com.martecyber.ares.projects.dto.LinkRetestFindingsRequest;
import com.martecyber.ares.projects.dto.ProjectRetestFindingDto;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Projects")
@RestController
@RequestMapping("/api/v1/organizations/{orgSlug}/projects/{projectRef}/retest")
public class ProjectRetestController {

    private final ProjectRetestService service;

    public ProjectRetestController(ProjectRetestService service) {
        this.service = service;
    }

    @Operation(summary = "List project retests", operationId = "listProjectRetests")
    @GetMapping("/findings")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<ProjectRetestFindingDto> list(@ProjectRef Long projectId) {
        return service.list(projectId);
    }

    @Operation(summary = "Search candidates", operationId = "searchCandidates")
    @GetMapping("/candidates")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public PagedResponse<FindingDto> searchCandidates(@ProjectRef Long projectId,
                                             @RequestParam(required = false) String severity,
                                             @RequestParam(defaultValue = "0") int page,
                                             @RequestParam(defaultValue = "25") int size) {
        return PagedResponse.of(service.searchCandidates(projectId, severity, page, size));
    }

    @Operation(summary = "Link (project retest)", operationId = "linkProjectRetest")
    @PostMapping("/findings")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ResponseEntity<Void> link(@ProjectRef Long projectId, @Valid @RequestBody LinkRetestFindingsRequest req) {
        service.link(projectId, req.findingIds());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Unlink (project retest)", operationId = "unlinkProjectRetest")
    @DeleteMapping("/findings/{findingCode}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ResponseEntity<Void> unlink(@ProjectRef Long projectId, @QueryRef(value = QueryRef.Kind.FINDING, name = "findingCode", path = true) Long findingId) {
        service.unlink(projectId, findingId);
        return ResponseEntity.noContent().build();
    }
}
