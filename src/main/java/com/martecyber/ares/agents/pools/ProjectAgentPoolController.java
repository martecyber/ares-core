package com.martecyber.ares.agents.pools;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.martecyber.ares.common.web.ProjectRef;
import com.martecyber.ares.agents.pools.dto.AgentPoolDtos.PoolDto;
import com.martecyber.ares.common.NotFoundException;
import com.martecyber.ares.projects.ProjectRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Project-scoped read API: which pools does this project have access to (via grants)?
 * Used by the project-level task creation UI in Phase 3.
 */
@Tag(name = "Agents")
@RestController
@RequestMapping("/api/v1/organizations/{orgSlug}/projects/{projectRef}/agent-pools")
public class ProjectAgentPoolController {

    private final AgentPoolService poolService;
    private final ProjectRepository projectRepo;

    private final com.martecyber.ares.users.OrgScopeService orgScope;

    public ProjectAgentPoolController(AgentPoolService poolService, ProjectRepository projectRepo, com.martecyber.ares.users.OrgScopeService orgScope) {
        this.orgScope = orgScope;
        this.poolService = poolService;
        this.projectRepo = projectRepo;
    }

    @Operation(summary = "List project agent pools", operationId = "listProjectAgentPools")
    @GetMapping
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<PoolDto> list(@ProjectRef Long engId) {
        orgScope.assertCurrentProjectAccess(engId);
        Long orgId = projectRepo.findById(engId)
            .map(p -> p.getOrganizationId())
            .orElseThrow(() -> NotFoundException.of("project", engId));
        return poolService.listForProject(orgId, engId);
    }
}
