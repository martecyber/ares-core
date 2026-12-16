package com.martecyber.ares.agents.tasks;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.martecyber.ares.agents.tasks.dto.AgentTaskDtos.GlobalTaskDto;
import com.martecyber.ares.common.PagedResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Cross-project agent task monitoring — powers the global ops view in the Job Queue UI. */
@Tag(name = "Agents")
@RestController
@RequestMapping("/api/v1/agent-tasks")
public class GlobalAgentTaskController {

    private final AgentTaskService service;
    private final AgentToolSpecRegistry agentToolSpecRegistry;

    private final com.martecyber.ares.users.OrgScopeService orgScope;

    public GlobalAgentTaskController(AgentTaskService service, AgentToolSpecRegistry agentToolSpecRegistry, com.martecyber.ares.users.OrgScopeService orgScope) {
        this.orgScope = orgScope;
        this.service  = service;
        this.agentToolSpecRegistry = agentToolSpecRegistry;
    }

    @Operation(summary = "Tools (global agent task)", operationId = "toolsGlobalAgentTask")
    @GetMapping("/tools")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<AgentToolSpec> tools() {
        return agentToolSpecRegistry.list();
    }

    @Operation(summary = "List global agent tasks", operationId = "listGlobalAgentTasks")
    @GetMapping
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public PagedResponse<GlobalTaskDto> list(
            @RequestParam(required = false) List<String> status,
            @RequestParam(required = false) List<String> tool,
            @RequestParam(required = false) Long poolId,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDir,
            @RequestParam(defaultValue = "0")  int page,
            @RequestParam(defaultValue = "50") int size) {
        return PagedResponse.of(service.listAll(status, tool, poolId, sortBy, sortDir, page, size,
            orgScope.currentAccessibleOrgIds()), t -> t);
    }

    /** Single-task detail — backs the read-only preview modal opened from the agent pool
     *  timeline's queue table and its load-graph bars. */
    @Operation(summary = "Get global agent task", operationId = "getGlobalAgentTask")
    @GetMapping("/{agentTaskId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public GlobalTaskDto get(@PathVariable("agentTaskId") Long id) {
        GlobalTaskDto dto = service.getGlobal(id);
        orgScope.assertCurrentCanSeeOrgOwned(dto.organizationId());
        return dto;
    }
}
