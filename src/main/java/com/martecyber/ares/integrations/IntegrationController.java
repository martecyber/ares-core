package com.martecyber.ares.integrations;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.martecyber.ares.common.web.QueryRef;
import com.martecyber.ares.common.PagedResponse;
import com.martecyber.ares.integrations.dto.*;
import com.martecyber.ares.plugins.PluginRepository;
import com.martecyber.ares.workflows.integrations.IntegrationActionHandler;
import com.martecyber.ares.workflows.integrations.IntegrationActionRegistry;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@Tag(name = "Integrations")
@RestController
@RequestMapping("/api/v1/integrations")
public class IntegrationController {

    private final IntegrationService svc;
    private final IntegrationActionRegistry actionRegistry;
    private final PluginRepository pluginRepo;

    private final com.martecyber.ares.users.OrgScopeService orgScope;

    public IntegrationController(IntegrationService svc, IntegrationActionRegistry actionRegistry, PluginRepository pluginRepo, com.martecyber.ares.users.OrgScopeService orgScope) {
        this.orgScope = orgScope;
        this.svc = svc;
        this.actionRegistry = actionRegistry;
        this.pluginRepo = pluginRepo;
    }

    /** Every currently-registered integration type — built-in AND plugin-provided (see
     *  {@code com.martecyber.ares.plugins.PluginLoader}) — so the frontend's "new integration"
     *  picker can stop hardcoding {@code INTEGRATION_TYPES} for anything a plugin brings. {@code
     *  icon} is only ever populated for a plugin-provided type (looked up by matching {@link
     *  IntegrationActionHandler#integrationType()} against {@code Plugin.pluginId} — the two are
     *  the same string by convention, see {@code plugin.json}'s own doc); a built-in type keeps
     *  its own curated icon on the frontend side instead.
     *  <p>{@code dataSourceOnly=true} restricts the result to {@link IntegrationActionHandler#isDataSourceIntegration()}
     *  types — used by the Data Sources "new integration" picker so Workflow-only action shims
     *  (KB sync, Bug Hunting sync, the orphaned {@code shodan-task} connector) don't show up as
     *  something creatable. The Workflow editor's own action catalog keeps calling this endpoint
     *  without the flag, since those shims ARE legitimate choices there. */
    @Operation(summary = "Types (integration)", operationId = "typesIntegration")
    @GetMapping("/types")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<IntegrationTypeDto> types(@RequestParam(defaultValue = "false") boolean dataSourceOnly) {
        return actionRegistry.all().stream()
            .filter(h -> !dataSourceOnly || h.isDataSourceIntegration())
            .map(h -> {
                var plugin = pluginRepo.findByPluginId(h.integrationType());
                return new IntegrationTypeDto(h.integrationType(), h.integrationTypeLabel(), h.describeActions(),
                    plugin.map(p -> p.getIcon()).orElse(null), plugin.map(p -> p.getIconLight()).orElse(null));
            })
            .toList();
    }

    @Operation(summary = "List integrations", operationId = "listIntegrations")
    @GetMapping
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public PagedResponse<IntegrationDto> list(
        @QueryRef(QueryRef.Kind.ORGANIZATION) Long organizationId,
        @RequestParam(required = false) String type,
        @RequestParam(required = false) String status,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "50") int size
    ) {
        if (organizationId != null) orgScope.assertCurrentOrgAccess(organizationId);
        return PagedResponse.of(svc.list(organizationId, type, status, page, size, orgScope.currentAccessibleOrgIds()));
    }

    @Operation(summary = "Get integration", operationId = "getIntegration")
    @GetMapping("/{integrationId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public IntegrationDto get(@PathVariable("integrationId") Long id) {
        IntegrationDto dto = svc.get(id);
        orgScope.assertCurrentCanSeeOrgOwned(dto.organizationId());
        return dto;
    }

    @Operation(summary = "Create integration", operationId = "createIntegration")
    @PostMapping
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<IntegrationDto> create(@Valid @RequestBody CreateIntegrationRequest req) {
        IntegrationDto created = svc.create(req);
        return ResponseEntity.created(URI.create("/api/v1/integrations/" + created.id())).body(created);
    }

    @Operation(summary = "Update integration", operationId = "updateIntegration")
    @PatchMapping("/{integrationId}")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public IntegrationDto update(@PathVariable("integrationId") Long id, @Valid @RequestBody UpdateIntegrationRequest req) {
        return svc.update(id, req);
    }

    @Operation(summary = "Delete integration", operationId = "deleteIntegration")
    @DeleteMapping("/{integrationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public void delete(@PathVariable("integrationId") Long id) { svc.delete(id); }

    @Operation(summary = "Test connection", operationId = "testConnection")
    @PostMapping("/{integrationId}/test")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public IntegrationDto testConnection(@PathVariable("integrationId") Long id) {
        return svc.testConnection(id);
    }

    // ── MSSP accounts ─────────────────────────────────────────────────────────

    @Operation(summary = "List mssp accounts", operationId = "listMsspAccounts")
    @GetMapping("/{integrationId}/mssp-accounts")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public List<java.util.Map<String, String>> listMsspAccounts(@PathVariable("integrationId") Long id) {
        return svc.listMsspAccounts(id);
    }

    // ── Greenbone tasks ────────────────────────────────────────────────────────

    @Operation(summary = "List greenbone tasks", operationId = "listGreenboneTasks")
    @GetMapping("/{integrationId}/greenbone-tasks")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public List<java.util.Map<String, String>> listGreenboneTasks(@PathVariable("integrationId") Long id) {
        return svc.listGreenboneTasks(id);
    }

    // ── Grants ────────────────────────────────────────────────────────────────

    @Operation(summary = "List grants (integration)", operationId = "listGrantsIntegration")
    @GetMapping("/{integrationId}/grants")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<IntegrationGrantDto> listGrants(@PathVariable("integrationId") Long id) {
        orgScope.assertCurrentCanSeeOrgOwned(svc.get(id).organizationId());
        // A platform integration is granted to many orgs — only show the caller's own grants.
        var visible = orgScope.currentAccessibleOrgIds();
        return svc.listGrants(id).stream()
            .filter(g -> orgScope.canSeeOrgOwned(visible, g.organizationId()))
            .toList();
    }

    @Operation(summary = "Create grant (integration)", operationId = "createGrantIntegration")
    @PostMapping("/{integrationId}/grants")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<IntegrationGrantDto> createGrant(
            @PathVariable("integrationId") Long id,
            @Valid @RequestBody CreateGrantRequest req) {
        IntegrationGrantDto created = svc.createGrant(id, req);
        return ResponseEntity.created(
            URI.create("/api/v1/integrations/" + id + "/grants/" + created.id())
        ).body(created);
    }

    @Operation(summary = "Revoke grant (integration)", operationId = "revokeGrantIntegration")
    @DeleteMapping("/{integrationId}/grants/{grantId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public void revokeGrant(@PathVariable("integrationId") Long id, @PathVariable Long grantId) {
        svc.revokeGrant(id, grantId);
    }
}
