package com.martecyber.ares.agents.pools;

import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.martecyber.ares.agents.pools.dto.AgentPoolDtos.*;
import com.martecyber.ares.agents.pools.dto.PoolTimelineDto;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Agents")
@RestController
@RequestMapping("/api/v1/agent-pools")
public class AgentPoolController {

    private final AgentPoolService service;

    private final com.martecyber.ares.users.OrgScopeService orgScope;

    public AgentPoolController(AgentPoolService service, com.martecyber.ares.users.OrgScopeService orgScope) {
        this.orgScope = orgScope;
        this.service = service;
    }

    @Operation(summary = "List agent pools", operationId = "listAgentPools")
    @GetMapping
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<PoolDto> list() {
        return service.list();
    }

    @Operation(summary = "Get agent pool", operationId = "getAgentPool")
    @GetMapping("/{agentPoolId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public PoolDto get(@PathVariable("agentPoolId") Long id) { return service.get(id); }

    @Operation(summary = "Create agent pool", operationId = "createAgentPool")
    @PostMapping
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ResponseEntity<PoolDto> create(@Valid @RequestBody CreatePool req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(req));
    }

    @Operation(summary = "Update agent pool", operationId = "updateAgentPool")
    @PatchMapping("/{agentPoolId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public PoolDto update(@PathVariable("agentPoolId") Long id, @Valid @RequestBody UpdatePool req) {
        return service.update(id, req);
    }

    @Operation(summary = "Delete agent pool", operationId = "deleteAgentPool")
    @DeleteMapping("/{agentPoolId}")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable("agentPoolId") Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    // ── Members ────────────────────────────────────────────────────────────

    @Operation(summary = "List members (agent pool)", operationId = "listMembersAgentPool")
    @GetMapping("/{agentPoolId}/members")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<Long> listMembers(@PathVariable("agentPoolId") Long id) { return service.listMembers(id); }

    @Operation(summary = "Set members (agent pool)", operationId = "setMembersAgentPool")
    @PutMapping("/{agentPoolId}/members")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ResponseEntity<Void> setMembers(@PathVariable("agentPoolId") Long id, @Valid @RequestBody SetMembers req) {
        service.setMembers(id, req.agentIds());
        return ResponseEntity.noContent().build();
    }

    // ── Grants ─────────────────────────────────────────────────────────────

    @Operation(summary = "List grants (agent pool)", operationId = "listGrantsAgentPool")
    @GetMapping("/{agentPoolId}/grants")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<GrantDto> listGrants(@PathVariable("agentPoolId") Long id) {
        // Pools are shared infrastructure, but each grant targets one client — only show the caller's.
        var visible = orgScope.currentAccessibleOrgIds();
        return service.listGrants(id).stream()
            .filter(g -> orgScope.canSeeOrgOwned(visible, g.organizationId()))
            .toList();
    }

    @Operation(summary = "Create grant (agent pool)", operationId = "createGrantAgentPool")
    @PostMapping("/{agentPoolId}/grants")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ResponseEntity<GrantDto> createGrant(@PathVariable("agentPoolId") Long id, @Valid @RequestBody CreateGrant req) {
        orgScope.assertCurrentOrgAccess(req.organizationId());
        if (req.projectId() != null) orgScope.assertCurrentProjectAccess(req.projectId());
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createGrant(id, req));
    }

    @Operation(summary = "Revoke grant (agent pool)", operationId = "revokeGrantAgentPool")
    @DeleteMapping("/{agentPoolId}/grants/{grantId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ResponseEntity<Void> revokeGrant(@PathVariable("agentPoolId") Long id, @PathVariable Long grantId) {
        orgScope.assertCurrentCanSeeOrgOwned(service.organizationIdOfGrant(grantId));
        service.revokeGrant(grantId);
        return ResponseEntity.noContent().build();
    }

    // ── Timeline ───────────────────────────────────────────────────────────

    /**
     * Gantt-style snapshot of the last {@code hours} of agent activity in this
     * pool, plus the current claimable-pending queue size. The frontend uses
     * this to draw rows-per-agent-slot and a queue indicator.
     */
    @Operation(summary = "Timeline (agent pool)", operationId = "timelineAgentPool")
    @GetMapping("/{agentPoolId}/timeline")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public PoolTimelineDto timeline(@PathVariable("agentPoolId") Long id,
                                     @RequestParam(defaultValue = "24") int hours) {
        return service.getTimeline(id, Math.max(1, Math.min(hours, 168)));
    }
}
