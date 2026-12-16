package com.martecyber.ares.projects.rules;

import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.martecyber.ares.common.web.ProjectRef;
import com.martecyber.ares.projects.rules.dto.CreateProjectRuleRequest;
import com.martecyber.ares.projects.rules.dto.ProjectRuleDto;
import com.martecyber.ares.projects.rules.dto.UpdateProjectRuleRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Projects")
@RestController
@RequestMapping("/api/v1/organizations/{orgSlug}/projects/{projectRef}/rules")
@PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
public class ProjectRuleController {

    private final ProjectRuleService service;

    private final com.martecyber.ares.users.OrgScopeService orgScope;

    public ProjectRuleController(ProjectRuleService service, com.martecyber.ares.users.OrgScopeService orgScope) {
        this.orgScope = orgScope;
        this.service = service;
    }

    @Operation(summary = "List project rules", operationId = "listProjectRules")
    @GetMapping
    public List<ProjectRuleDto> list(@ProjectRef Long projectId) {
        orgScope.assertCurrentProjectAccess(projectId);
        return service.list(projectId);
    }

    @Operation(summary = "Create project rule", operationId = "createProjectRule")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectRuleDto create(@ProjectRef Long projectId,
                                  @Valid @RequestBody CreateProjectRuleRequest req) {
        orgScope.assertCurrentProjectAccess(projectId);
        return service.create(projectId, req);
    }

    @Operation(summary = "Update project rule", operationId = "updateProjectRule")
    @PatchMapping("/{ruleId}")
    public ProjectRuleDto update(@ProjectRef Long projectId,
                                  @PathVariable("ruleId") Long id,
                                  @Valid @RequestBody UpdateProjectRuleRequest req) {
        orgScope.assertCurrentProjectAccess(projectId);
        return service.update(projectId, id, req);
    }

    @Operation(summary = "Delete project rule", operationId = "deleteProjectRule")
    @DeleteMapping("/{ruleId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@ProjectRef Long projectId, @PathVariable("ruleId") Long id) {
        orgScope.assertCurrentProjectAccess(projectId);
        service.delete(projectId, id);
    }
}
