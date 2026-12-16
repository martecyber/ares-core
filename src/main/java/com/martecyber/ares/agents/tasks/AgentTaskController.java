package com.martecyber.ares.agents.tasks;

import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.martecyber.ares.common.web.ProjectRef;
import com.martecyber.ares.agents.tasks.dto.AgentTaskDtos.*;
import com.martecyber.ares.common.PagedResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Project-scoped task management: list, create, cancel. Tool catalog discovery. */
@Tag(name = "Agents")
@RestController
@RequestMapping("/api/v1/organizations/{orgSlug}/projects/{projectRef}/agent-tasks")
public class AgentTaskController {

    private final AgentTaskService service;
    private final AgentToolSpecRegistry agentToolSpecRegistry;
    private final TargetResolver resolver;

    private final com.martecyber.ares.users.OrgScopeService orgScope;

    public AgentTaskController(AgentTaskService service, AgentToolSpecRegistry agentToolSpecRegistry, TargetResolver resolver, com.martecyber.ares.users.OrgScopeService orgScope) {
        this.orgScope = orgScope;
        this.service = service;
        this.agentToolSpecRegistry = agentToolSpecRegistry;
        this.resolver = resolver;
    }

    @Operation(summary = "List agent tasks", operationId = "listAgentTasks")
    @GetMapping
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public PagedResponse<TaskDto> list(@ProjectRef Long engId,
                                        @RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "50") int size) {
        orgScope.assertCurrentProjectAccess(engId);
        return PagedResponse.of(service.listForProject(engId, page, size), t -> t);
    }

    @Operation(summary = "Tools (agent task)", operationId = "toolsAgentTask")
    @GetMapping("/tools")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<AgentToolSpec> tools() { return agentToolSpecRegistry.list(); }

    /**
     * Preview the targets a selector would resolve to for this project, right now.
     * Used by the task form dialog to show a live "N targets" count and to populate
     * the exclude-picker list — so the cap is high enough for the operator to see and
     * curate the full set, not just a teaser sample.
     */
    @Operation(summary = "Preview targets", operationId = "previewTargets")
    @PostMapping("/preview-targets")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public TargetPreviewResponse previewTargets(@ProjectRef Long engId,
                                                         @Valid @RequestBody PreviewRequest req) {
        orgScope.assertCurrentProjectAccess(engId);
        if (req == null || req.targetsFrom() == null) {
            return new TargetPreviewResponse(0, List.of(), List.of());
        }
        List<String> resolved = resolver.resolveUnlimited(engId, req.targetsFrom());
        int cap = Math.min(resolved.size(), 1000);
        List<String> items = resolved.subList(0, cap);
        return new TargetPreviewResponse(resolved.size(), items, resolved.size() > 20 ? resolved.subList(0, 20) : resolved);
    }

    public record PreviewRequest(java.util.Map<String, Object> targetsFrom) {}

    @Operation(summary = "Create agent task", operationId = "createAgentTask")
    @PostMapping
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ResponseEntity<List<TaskDto>> create(@ProjectRef Long engId,
                                                 @Valid @RequestBody CreateTask req,
                                                 Authentication auth) {
        orgScope.assertCurrentProjectAccess(engId);
        Long createdBy = parseUserId(auth);
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createAll(engId, req, createdBy));
    }

    @Operation(summary = "Cancel (agent task)", operationId = "cancelAgentTask")
    @PostMapping("/{taskId}/cancel")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public TaskDto cancel(@ProjectRef Long engId, @PathVariable Long taskId) {
        orgScope.assertCurrentProjectAccess(engId);
        return service.cancel(engId, taskId);
    }

    private static Long parseUserId(Authentication auth) {
        if (auth == null || auth.getName() == null) return null;
        try { return Long.parseLong(auth.getName()); } catch (NumberFormatException e) { return null; }
    }
}
