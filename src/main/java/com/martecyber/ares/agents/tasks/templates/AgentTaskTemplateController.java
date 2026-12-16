package com.martecyber.ares.agents.tasks.templates;

import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.martecyber.ares.agents.tasks.AgentToolSpec;
import com.martecyber.ares.agents.tasks.AgentToolSpecRegistry;
import com.martecyber.ares.common.PagedResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.net.URI;
import java.util.List;

/** KB endpoint for reusable agent-task configurations. */
@Tag(name = "Agents")
@RestController
@RequestMapping("/api/v1/agent-task-templates")
public class AgentTaskTemplateController {

    private final AgentTaskTemplateService service;
    private final AgentToolSpecRegistry agentToolSpecRegistry;

    private final com.martecyber.ares.users.OrgScopeService orgScope;

    public AgentTaskTemplateController(AgentTaskTemplateService service, AgentToolSpecRegistry agentToolSpecRegistry, com.martecyber.ares.users.OrgScopeService orgScope) {
        this.orgScope = orgScope;
        this.service = service;
        this.agentToolSpecRegistry = agentToolSpecRegistry;
    }

    @Operation(summary = "List agent task templates", operationId = "listAgentTaskTemplates")
    @GetMapping
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public PagedResponse<AgentTaskTemplateDto> list(
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "50") int size
    ) {
        return PagedResponse.of(service.list(page, size), t -> t);
    }

    /**
     * Project-agnostic tool catalog (used by the KB edit dialog, which has no
     * project context — templates only bind to a project when applied).
     */
    @Operation(summary = "Tools (agent task template)", operationId = "toolsAgentTaskTemplate")
    @GetMapping("/tools")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<AgentToolSpec> tools() {
        return agentToolSpecRegistry.list();
    }

    @Operation(summary = "Get agent task template", operationId = "getAgentTaskTemplate")
    @GetMapping("/{agentTaskTemplateId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public AgentTaskTemplateDto get(@PathVariable("agentTaskTemplateId") Long id) {
        return service.get(id);
    }

    @Operation(summary = "Create agent task template", operationId = "createAgentTaskTemplate")
    @PostMapping
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ResponseEntity<AgentTaskTemplateDto> create(@RequestParam(defaultValue = "false") boolean overwrite,
                                                       @Valid @RequestBody AgentTaskTemplateService.CreateOrUpdateRequest req) {
        AgentTaskTemplateDto result = service.create(req, overwrite);
        return overwrite
            ? ResponseEntity.ok(result)
            : ResponseEntity.status(HttpStatus.CREATED)
                .location(URI.create("/api/v1/agent-task-templates/" + result.id()))
                .body(result);
    }

    @Operation(summary = "Update agent task template", operationId = "updateAgentTaskTemplate")
    @PutMapping("/{agentTaskTemplateId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public AgentTaskTemplateDto update(@PathVariable("agentTaskTemplateId") Long id,
                                       @Valid @RequestBody AgentTaskTemplateService.CreateOrUpdateRequest req) {
        return service.update(id, req);
    }

    @Operation(summary = "From task (agent task template)", operationId = "fromTaskAgentTaskTemplate")
    @PostMapping("/from-task/{taskId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ResponseEntity<AgentTaskTemplateDto> fromTask(@PathVariable Long taskId,
                                                          @RequestParam(defaultValue = "false") boolean overwrite,
                                                          @Valid @RequestBody(required = false) AgentTaskTemplateService.FromTaskRequest req) {
        orgScope.assertCurrentProjectAccess(service.projectIdOfTask(taskId));
        AgentTaskTemplateDto result = service.createFromTask(taskId, req, overwrite);
        return overwrite
            ? ResponseEntity.ok(result)
            : ResponseEntity.status(HttpStatus.CREATED)
                .location(URI.create("/api/v1/agent-task-templates/" + result.id()))
                .body(result);
    }

    @Operation(summary = "Delete agent task template", operationId = "deleteAgentTaskTemplate")
    @DeleteMapping("/{agentTaskTemplateId}")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable("agentTaskTemplateId") Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    // ── Export / import ─────────────────────────────────────────────────────────

    @Operation(summary = "Export one (agent task template)", operationId = "exportOneAgentTaskTemplate")
    @GetMapping("/{agentTaskTemplateId}/export")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ResponseEntity<AgentTaskTemplateService.CreateOrUpdateRequest> exportOne(@PathVariable("agentTaskTemplateId") Long id) {
        AgentTaskTemplateService.CreateOrUpdateRequest data = service.exportOne(id);
        String filename = "agent-task-template-" + id + ".json";
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
            .contentType(MediaType.APPLICATION_JSON)
            .body(data);
    }

    @Operation(summary = "Export zip (agent task template)", operationId = "exportZipAgentTaskTemplate")
    @PostMapping("/export-zip")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ResponseEntity<byte[]> exportZip(@Valid @RequestBody List<Long> ids) {
        byte[] zip = service.exportZip(ids);
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"agent-task-templates.zip\"")
            .contentType(MediaType.parseMediaType("application/zip"))
            .body(zip);
    }

    @Operation(summary = "Import files (agent task template)", operationId = "importFilesAgentTaskTemplate")
    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public AgentTaskTemplateImportResult importFiles(@RequestParam("files") List<MultipartFile> files) {
        return service.importFiles(files);
    }
}
