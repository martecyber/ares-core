package com.martecyber.ares.projects.testing;

import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.martecyber.ares.common.web.ProjectRef;
import com.martecyber.ares.projects.testing.dto.ProjectTestingGuideDto;
import com.martecyber.ares.projects.testing.dto.ProjectTestingGuideItemDto;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Per-project testing checklists (assigned KB guides + item status/notes). */
@Tag(name = "Projects")
@RestController
@RequestMapping("/api/v1/organizations/{orgSlug}/projects/{projectRef}/testing-guides")
@PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
public class ProjectTestingGuideController {

    private final ProjectTestingGuideService service;

    private final com.martecyber.ares.users.OrgScopeService orgScope;

    public ProjectTestingGuideController(ProjectTestingGuideService service, com.martecyber.ares.users.OrgScopeService orgScope) {
        this.orgScope = orgScope;
        this.service = service;
    }

    @Operation(summary = "List project testing guides", operationId = "listProjectTestingGuides")
    @GetMapping
    public List<ProjectTestingGuideDto> list(@ProjectRef Long projectId) {
        orgScope.assertCurrentProjectAccess(projectId);
        return service.list(projectId);
    }

    @Operation(summary = "Assign (project testing guide)", operationId = "assignProjectTestingGuide")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectTestingGuideDto assign(@ProjectRef Long projectId,
                                         @Valid @RequestBody ProjectTestingGuideService.AssignRequest req) {
        orgScope.assertCurrentProjectAccess(projectId);
        return service.assign(projectId, req.guideId());
    }

    @Operation(summary = "Resync (project testing guide)", operationId = "resyncProjectTestingGuide")
    @PostMapping("/{ptgId}/resync")
    public ProjectTestingGuideDto resync(@ProjectRef Long projectId, @PathVariable Long ptgId) {
        orgScope.assertCurrentProjectAccess(projectId);
        return service.resync(projectId, ptgId);
    }

    @Operation(summary = "Remove (project testing guide)", operationId = "removeProjectTestingGuide")
    @DeleteMapping("/{ptgId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@ProjectRef Long projectId, @PathVariable Long ptgId) {
        orgScope.assertCurrentProjectAccess(projectId);
        service.remove(projectId, ptgId);
    }

    @Operation(summary = "Update item (project testing guide)", operationId = "updateItemProjectTestingGuide")
    @PatchMapping("/{ptgId}/items/{itemId}")
    public ProjectTestingGuideItemDto updateItem(@ProjectRef Long projectId,
                                                 @PathVariable Long ptgId,
                                                 @PathVariable Long itemId,
                                                 @Valid @RequestBody ProjectTestingGuideService.ItemPatch patch) {
        orgScope.assertCurrentProjectAccess(projectId);
        return service.updateItem(projectId, ptgId, itemId, patch);
    }
}
