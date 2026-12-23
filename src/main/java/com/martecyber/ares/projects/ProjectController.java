package com.martecyber.ares.projects;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.martecyber.ares.common.web.QueryRef;
import com.martecyber.ares.common.web.AssetRef;
import com.martecyber.ares.common.EntityCodes;
import com.martecyber.ares.common.web.ProjectRef;
import com.martecyber.ares.assets.AssetRelationshipService;
import com.martecyber.ares.assets.AssetRepository;
import com.martecyber.ares.common.PagedResponse;
import com.martecyber.ares.imports.AssetImportHelper;
import com.martecyber.ares.imports.ParsedAsset;
import com.martecyber.ares.projects.dto.*;
import com.martecyber.ares.projects.AssetScopeClassifier;
import com.martecyber.ares.users.OrgScopeService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Tag(name = "Projects")
@RestController
@RequestMapping("/api/v1")
public class ProjectController {

    private final ProjectService service;
    private final ProjectAssetAccessService assetAccessSvc;
    private final ScopeEntryAssetDeriver deriver;
    private final AssetScopeClassifier classifier;
    private final ScopeClassifyScheduler scheduler;
    private final AssetImportHelper assetHelper;
    private final AssetRepository assetRepo;
    private final ProjectRepository projectRepo;
    private final MonitorStatsService monitorStats;
    private final AssetRelationshipService relSvc;
    private final OrgScopeService orgScope;

    private final com.martecyber.ares.organizations.OrganizationRepository organizations;

    public ProjectController(ProjectService service, ProjectAssetAccessService assetAccessSvc,
                             ScopeEntryAssetDeriver deriver, AssetScopeClassifier classifier,
                             ScopeClassifyScheduler scheduler,
                             AssetImportHelper assetHelper, AssetRepository assetRepo,
                             ProjectRepository projectRepo, MonitorStatsService monitorStats,
                             AssetRelationshipService relSvc, OrgScopeService orgScope,
                             com.martecyber.ares.organizations.OrganizationRepository organizations) {
        this.organizations = organizations;
        this.orgScope = orgScope;
        this.service = service;
        this.assetAccessSvc = assetAccessSvc;
        this.deriver = deriver;
        this.classifier = classifier;
        this.scheduler = scheduler;
        this.assetHelper = assetHelper;
        this.assetRepo = assetRepo;
        this.relSvc = relSvc;
        this.projectRepo = projectRepo;
        this.monitorStats = monitorStats;
    }

    /**
     * MSSP_OPERATOR is restricted to its assigned organizations, so the role check in
     * {@code @PreAuthorize} is not enough on its own — every project-scoped endpoint an
     * operator can reach must also check the project's organization. (MSSP_ADMIN-only
     * endpoints don't need it: the platform admin is unrestricted.)
     */
    private void checkProject(Long projectId) {
        orgScope.assertProjectAccess(SecurityContextHolder.getContext().getAuthentication(), projectId);
    }

    public record ManualAssetRequest(String type, String identifier, Map<String, Object> metadata, String hostSubtype,
                                      List<String> hostnames, String displayName) {}

    @Operation(summary = "Schedule (project)", operationId = "scheduleProject")
    @GetMapping("/projects/schedule")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<ProjectDto> schedule(
        @RequestParam String start,
        @RequestParam String end,
        Authentication auth
    ) {
        java.util.Set<Long> orgs = orgScope.accessibleOrgIds(auth); // null = unrestricted
        return service.schedule(LocalDate.parse(start), LocalDate.parse(end)).stream()
            .filter(p -> orgs == null || orgs.contains(p.organizationId()))
            .toList();
    }

    @Operation(summary = "Preview code (project)", operationId = "previewCodeProject")
    @GetMapping("/projects/preview-code")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ProjectCodeResponse previewCode(
        @QueryRef(value = QueryRef.Kind.ORGANIZATION, required = true) Long organizationId,
        @RequestParam(required = false) Long typeId,
        Authentication auth
    ) {
        orgScope.assertOrgAccess(auth, organizationId);
        return new ProjectCodeResponse(service.previewCode(organizationId, typeId));
    }

    @Operation(summary = "List projects", operationId = "listProjects")
    @GetMapping("/projects")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public PagedResponse<ProjectDto> list(
        @QueryRef(QueryRef.Kind.ORGANIZATION) Long organizationId,
        @RequestParam(required = false) String status,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "50") int size,
        Authentication auth
    ) {
        return PagedResponse.of(service.list(organizationId, status, page, size, auth), e -> e);
    }

    @Operation(summary = "Get project", operationId = "getProject")
    @GetMapping("/organizations/{orgSlug}/projects/{projectRef}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public ProjectDto get(@ProjectRef Long id, Authentication auth) {
        return service.get(id, auth);
    }

    @Operation(summary = "Create project", operationId = "createProject")
    @PostMapping("/projects")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ResponseEntity<ProjectDto> create(@Valid @RequestBody CreateProjectRequest req, Authentication auth) {
        orgScope.assertOrgAccess(auth, req.organizationId());
        ProjectDto created = service.create(req);
        String slug = organizations.findById(created.organizationId()).orElseThrow().getSlug();
        String ref = created.code().substring(EntityCodes.orgPrefix(slug).length() + 1);
        return ResponseEntity.created(URI.create(
            "/api/v1/organizations/" + slug + "/projects/" + ref.toLowerCase(java.util.Locale.ROOT))).body(created);
    }

    @Operation(summary = "Update project", operationId = "updateProject")
    @PatchMapping("/organizations/{orgSlug}/projects/{projectRef}")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ProjectDto update(@ProjectRef Long id, @Valid @RequestBody UpdateProjectRequest req) {
        return service.update(id, req);
    }

    @Operation(summary = "Complete (project)", operationId = "completeProject")
    @PostMapping("/organizations/{orgSlug}/projects/{projectRef}/complete")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ProjectDto complete(@ProjectRef Long id) {
        checkProject(id);
        return service.complete(id);
    }

    @Operation(summary = "Reopen (project)", operationId = "reopenProject")
    @PostMapping("/organizations/{orgSlug}/projects/{projectRef}/reopen")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ProjectDto reopen(@ProjectRef Long id) {
        return service.reopen(id);
    }

    @Operation(summary = "Approve iteration", operationId = "approveIteration")
    @PostMapping("/organizations/{orgSlug}/projects/{projectRef}/approve-iteration")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ProjectDto approveIteration(@ProjectRef Long id) {
        checkProject(id);
        return service.approveIteration(id);
    }

    @Operation(summary = "Delete project", operationId = "deleteProject")
    @DeleteMapping("/organizations/{orgSlug}/projects/{projectRef}")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<Void> delete(@ProjectRef Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Add scope (project)", operationId = "addScopeProject")
    @PostMapping("/organizations/{orgSlug}/projects/{projectRef}/scope")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ResponseEntity<List<ScopeEntryDto>> addScope(@ProjectRef Long id, @Valid @RequestBody AddScopeEntryRequest req) {
        checkProject(id);
        List<ScopeEntryDto> entries = service.addScopeEntries(id, req);
        return ResponseEntity.status(org.springframework.http.HttpStatus.CREATED).body(entries);
    }

    @Operation(summary = "Remove scope (project)", operationId = "removeScopeProject")
    @DeleteMapping("/organizations/{orgSlug}/projects/{projectRef}/scope/{entryId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ResponseEntity<Void> removeScope(@ProjectRef Long id, @PathVariable Long entryId) {
        checkProject(id);
        service.removeScopeEntry(id, entryId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Derive assets from scope", operationId = "deriveAssetsFromScope")
    @PostMapping("/organizations/{orgSlug}/projects/{projectRef}/scope/derive")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public DeriveAssetsResponse deriveAssetsFromScope(@ProjectRef Long id) {
        checkProject(id);
        ScopeEntryAssetDeriver.DeriveResult result = deriver.deriveAll(id);
        return new DeriveAssetsResponse(result.derived(), result.skipped());
    }

    @Operation(summary = "Add member (project)", operationId = "addMemberProject")
    @PostMapping("/organizations/{orgSlug}/projects/{projectRef}/members")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<ProjectDto.MemberDto> addMember(@ProjectRef Long id, @Valid @RequestBody AddMemberRequest req) {
        ProjectDto.MemberDto member = service.addMember(id, req);
        return ResponseEntity.status(HttpStatus.CREATED).body(member);
    }

    @Operation(summary = "Remove member (project)", operationId = "removeMemberProject")
    @DeleteMapping("/organizations/{orgSlug}/projects/{projectRef}/members/{userId}")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<Void> removeMember(@ProjectRef Long id, @PathVariable Long userId,
                                             @org.springframework.web.bind.annotation.RequestParam String role) {
        service.removeMember(id, userId, role);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Get my role (project)", operationId = "getMyRoleProject")
    @GetMapping("/organizations/{orgSlug}/projects/{projectRef}/my-role")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ProjectRoleResponse getMyRole(@ProjectRef Long id) {
        checkProject(id);
        String role = service.getMyProjectRole(id);
        return new ProjectRoleResponse(role != null ? role : "");
    }

    @Operation(summary = "List assets (project)", operationId = "listAssetsProject")
    @GetMapping("/organizations/{orgSlug}/projects/{projectRef}/assets")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<Long> listAssets(@ProjectRef Long id) {
        checkProject(id);
        return assetAccessSvc.listAssetIds(id);
    }

    @Operation(summary = "Add asset (project)", operationId = "addAssetProject")
    @PostMapping("/organizations/{orgSlug}/projects/{projectRef}/assets/{assetRef}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public void addAsset(@ProjectRef Long id, @AssetRef Long assetId) {
        checkProject(id);
        assetAccessSvc.add(id, assetId);
    }

    @Operation(summary = "Remove asset (project)", operationId = "removeAssetProject")
    @DeleteMapping("/organizations/{orgSlug}/projects/{projectRef}/assets/{assetRef}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public void removeAsset(@ProjectRef Long id, @AssetRef Long assetId) {
        checkProject(id);
        assetAccessSvc.remove(id, assetId);
    }

    /** Hides a relationship from this project's graph — the relationship itself (org-wide)
     *  is untouched, unlike {@code DELETE /assets/{id}/relationships} which is a hard delete. */
    @Operation(summary = "Hide relationship", operationId = "hideRelationship")
    @DeleteMapping("/organizations/{orgSlug}/projects/{projectRef}/relationships")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public void hideRelationship(@ProjectRef Long id,
                                  @QueryRef(value = QueryRef.Kind.ASSET, name = "from", required = true) Long fromAssetId,
                                  @QueryRef(value = QueryRef.Kind.ASSET, name = "to", required = true) Long toAssetId,
                                  @RequestParam String linkType) {
        checkProject(id);
        relSvc.hideForProject(id, fromAssetId, toAssetId, linkType);
    }

    /**
     * Manually add an asset to a project by type+identifier.
     * If an asset with that (org, type, identifier) already exists it is reused;
     * otherwise a new asset is created. Either way the asset is linked to the project.
     * Returns the asset data plus a `created` flag indicating whether a new asset was made.
     */
    @Operation(summary = "Add asset manually", operationId = "addAssetManually")
    @PostMapping("/organizations/{orgSlug}/projects/{projectRef}/assets/manual")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ManualAssetResponse addAssetManually(@ProjectRef Long id,
                                                 @Valid @RequestBody ManualAssetRequest req) {
        checkProject(id);
        Project project = projectRepo.findById(id)
            .orElseThrow(() -> com.martecyber.ares.common.NotFoundException.of("project", id));

        // Normalized first, so "Example.COM " finds the existing example.com instead of
        // creating a near-duplicate that later imports would never match.
        String identifier = com.martecyber.ares.assets.AssetIdentifierRules.normalize(req.type(), req.identifier());

        boolean existed = assetRepo.findByOrganizationIdAndTypeAndIdentifier(
            project.getOrganizationId(), req.type(), identifier).isPresent();
        if (!existed) com.martecyber.ares.assets.AssetTypeRegistry.requireCreatable(req.type());

        Long assetId = assetHelper.resolveOrCreate(project.getOrganizationId(),
            new ParsedAsset(identifier, req.type(), req.metadata() != null ? req.metadata() : Map.of()));

        assetAccessSvc.add(id, assetId);

        com.martecyber.ares.assets.Asset asset = assetRepo.findById(assetId)
            .orElseThrow(() -> com.martecyber.ares.common.NotFoundException.of("asset", assetId));

        // Display name only on actual creation — reusing an existing asset must not rename it.
        String displayName = com.martecyber.ares.assets.AssetIdentifierRules.normalizeDisplayName(req.displayName());
        if (!existed && displayName != null) {
            asset.setDisplayName(displayName);
            assetRepo.save(asset);
        }

        // Only set on actual creation — reusing an existing host must not overwrite its subtype
        // or pin a Name it didn't ask to pin.
        if (!existed && com.martecyber.ares.assets.AssetType.HOST.equals(req.type())) {
            String subtype = req.hostSubtype();
            asset.setHostSubtype(com.martecyber.ares.assets.HostSubtype.ALL.contains(subtype)
                ? subtype : com.martecyber.ares.assets.HostSubtype.UNKNOWN);
            if (req.hostnames() != null && !req.hostnames().isEmpty()) {
                asset.setHostnames(req.hostnames());
            }
            // A manually-created host always has an explicit, required identifier — pin it,
            // same as directly editing Name does (see AssetService.create/update).
            asset.setNameOverride(true);
            assetRepo.save(asset);
        }

        return new ManualAssetResponse(asset.getId(), asset.getCode() != null ? asset.getCode() : "", asset.getType(), asset.getIdentifier(), !existed);
    }

    // ── Scope classification ───────────────────────────────────────────────

    /** Schedules an async scope reclassification. Returns 202 immediately. */
    @Operation(summary = "Classify scope", operationId = "classifyScope")
    @PostMapping("/organizations/{orgSlug}/projects/{projectRef}/classify-scope")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ResponseEntity<ScheduledResponse> classifyScope(@ProjectRef Long id) {
        checkProject(id);
        scheduler.schedule(id);
        return ResponseEntity.accepted().body(new ScheduledResponse(true));
    }

    /** Polls whether a scope classification is currently running for this project. */
    @Operation(summary = "Classify scope status", operationId = "classifyScopeStatus")
    @GetMapping("/organizations/{orgSlug}/projects/{projectRef}/classify-scope/status")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public RunningResponse classifyScopeStatus(@ProjectRef Long id) {
        checkProject(id);
        return new RunningResponse(scheduler.isClassifying(id));
    }

    /** Returns scope status for every asset in the project (assetId → {status, override}). */
    @Operation(summary = "Get scope statuses", operationId = "getScopeStatuses")
    @GetMapping("/organizations/{orgSlug}/projects/{projectRef}/scope-status")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public Map<Long, ScopeStatusDto> getScopeStatuses(@ProjectRef Long id) {
        checkProject(id);
        return assetAccessSvc.getScopeStatuses(id);
    }

    /** Manually override the scope status for one asset. Sets override=true. */
    @Operation(summary = "Set override (project)", operationId = "setOverrideProject")
    @PatchMapping("/organizations/{orgSlug}/projects/{projectRef}/scope-status/{assetRef}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ScopeStatusDto setOverride(
        @ProjectRef Long id,
        @AssetRef Long assetId,
        @Valid @RequestBody ScopeOverrideRequest body
    ) {
        checkProject(id);
        String status = body.status();
        if (!java.util.Set.of(AssetScopeClassifier.IN_SCOPE, AssetScopeClassifier.OUT_OF_SCOPE, AssetScopeClassifier.INDETERMINATE).contains(status)) {
            throw new IllegalArgumentException("Invalid status: " + status);
        }
        return assetAccessSvc.setOverride(id, assetId, status);
    }

    /** Clears manual override — the classifier may update this asset on next run. */
    @Operation(summary = "Clear override", operationId = "clearOverride")
    @DeleteMapping("/organizations/{orgSlug}/projects/{projectRef}/scope-status/{assetRef}/override")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public void clearOverride(@ProjectRef Long id, @AssetRef Long assetId) {
        checkProject(id);
        assetAccessSvc.clearOverride(id, assetId);
    }

    /** Explains why an asset has its current scope status (direct matches + propagation sources). */
    @Operation(summary = "Explain scope", operationId = "explainScope")
    @GetMapping("/organizations/{orgSlug}/projects/{projectRef}/assets/{assetRef}/scope-explain")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public com.martecyber.ares.projects.dto.ScopeExplainDto explainScope(
        @ProjectRef Long id, @AssetRef Long assetId) {
        checkProject(id);
        return classifier.explainScope(id, assetId);
    }

    // ── Iterations ──────────────────────────────────────────────────────────────

    @Operation(summary = "List iterations", operationId = "listIterations")
    @GetMapping("/organizations/{orgSlug}/projects/{projectRef}/iterations")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<ProjectService.ProjectIterationDto> listIterations(@ProjectRef Long id) {
        checkProject(id);
        return service.listIterations(id);
    }

    @Operation(summary = "Update iteration", operationId = "updateIteration")
    @PatchMapping("/organizations/{orgSlug}/projects/{projectRef}/iterations/{label}")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ProjectService.ProjectIterationDto updateIteration(
        @ProjectRef Long id,
        @PathVariable String label,
        @Valid @RequestBody IterationDatesRequest body
    ) {
        return service.updateIteration(id, label, body.actualStart(), body.actualEnd());
    }

    // ── MONITOR stats ─────────────────────────────────────────────────────────

    @Operation(summary = "Monitor stats", operationId = "monitorStats")
    @GetMapping("/organizations/{orgSlug}/projects/{projectRef}/monitor-stats")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public MonitorStatsService.MonitorStats monitorStats(@ProjectRef Long id) {
        checkProject(id);
        return monitorStats.compute(id);
    }
}
