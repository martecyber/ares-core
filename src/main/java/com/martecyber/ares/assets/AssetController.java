package com.martecyber.ares.assets;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.martecyber.ares.common.web.QueryRef;
import com.martecyber.ares.common.web.AssetRef;
import com.martecyber.ares.assets.dto.AssetNeighborhoodDto;
import com.martecyber.ares.assets.dto.AssetRelationshipDetailDto;
import com.martecyber.ares.assets.dto.AssetRelationshipDto;
import com.martecyber.ares.assets.dto.CreateAssetRelationshipRequest;
import com.martecyber.ares.assets.dto.CreateWebEndpointHttpSampleRequest;
import com.martecyber.ares.assets.dto.WebEndpointHttpSampleDto;
import com.martecyber.ares.common.PagedResponse;
import org.springframework.web.server.ResponseStatusException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Tag(name = "Assets")
@RestController
@RequestMapping("/api/v1")
public class AssetController {

    private final AssetService service;
    private final AssetRelationshipService relSvc;
    private final WebEndpointHttpSampleService sampleSvc;
    private final AssetMergeService mergeSvc;
    private final ServiceVisibilityRepository visibilityRepo;
    private final AssetToolSightingService sightingSvc;
    private final com.martecyber.ares.users.OrgScopeService orgScope;
    private final com.martecyber.ares.projects.ScopeClassifyScheduler scopeScheduler;

    public AssetController(AssetService service, AssetRelationshipService relSvc,
                           WebEndpointHttpSampleService sampleSvc, AssetMergeService mergeSvc,
                           ServiceVisibilityRepository visibilityRepo,
                           AssetToolSightingService sightingSvc,
                           com.martecyber.ares.users.OrgScopeService orgScope,
                           @org.springframework.context.annotation.Lazy
                           com.martecyber.ares.projects.ScopeClassifyScheduler scopeScheduler) {
        this.scopeScheduler = scopeScheduler;
        this.service        = service;
        this.relSvc         = relSvc;
        this.sampleSvc      = sampleSvc;
        this.mergeSvc       = mergeSvc;
        this.visibilityRepo = visibilityRepo;
        this.sightingSvc    = sightingSvc;
        this.orgScope       = orgScope;
    }

    @Operation(summary = "List assets", operationId = "listAssets")
    @GetMapping("/assets")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public PagedResponse<AssetResponse> list(
        @QueryRef(QueryRef.Kind.ORGANIZATION) Long organizationId,
        @QueryRef(QueryRef.Kind.PROJECT) Long projectId,
        @RequestParam(required = false) String type,
        @RequestParam(required = false) String q,
        @RequestParam(required = false) List<String> scopeStatus,
        @RequestParam(required = false) String protocol,
        @RequestParam(required = false) List<String> types,
        @RequestParam(required = false) List<String> hostSubtypes,
        @RequestParam(required = false) List<String> visibility,
        @RequestParam(required = false) String aql,
        @RequestParam(required = false) String sortBy,
        @RequestParam(required = false) String sortDir,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "50") int size
    ) {
        // aql present -> discrete filter params ignored, same coexistence rule as Detection's/Finding's.
        if (aql != null && !aql.isBlank()) {
            return PagedResponse.of(
                service.listByAql(organizationId, projectId, aql, sortBy, sortDir, page, size), AssetResponse::of);
        }
        return PagedResponse.of(
            service.list(organizationId, projectId, type, q, scopeStatus, protocol,
                types, hostSubtypes, visibility, sortBy, sortDir, page, size),
            AssetResponse::of);
    }

    @Operation(summary = "Type counts (asset)", operationId = "typeCountsAsset")
    @GetMapping("/assets/type-counts")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public java.util.Map<String, Long> typeCounts(
        @QueryRef(QueryRef.Kind.ORGANIZATION) Long organizationId,
        @QueryRef(QueryRef.Kind.PROJECT) Long projectId
    ) {
        return service.countByType(organizationId, projectId);
    }

    @Operation(summary = "Get asset", operationId = "getAsset")
    @GetMapping("/organizations/{orgSlug}/assets/{assetRef}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public AssetResponse get(@AssetRef Long id) {
        return AssetResponse.of(service.get(id));
    }

    @Operation(summary = "Create asset", operationId = "createAsset")
    @PostMapping("/assets")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ResponseEntity<AssetResponse> create(@Valid @RequestBody CreateAssetRequest req) {
        Asset created = service.create(req.organizationId(), req.code(), req.type(), req.identifier(),
            req.metadata(), req.hostSubtype(), req.hostnames(), req.displayName());
        return ResponseEntity.created(URI.create("/api/v1/assets/" + created.getId())).body(AssetResponse.of(created));
    }

    @Operation(summary = "Update asset", operationId = "updateAsset")
    @PatchMapping("/organizations/{orgSlug}/assets/{assetRef}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public AssetResponse update(@AssetRef Long id, @Valid @RequestBody UpdateAssetRequest req) {
        return AssetResponse.of(service.update(id, req.type(), req.identifier(), req.metadata(), req.hostSubtype(),
            req.hostnames(), req.nameOverride(), req.displayName()));
    }

    @Operation(summary = "Delete asset", operationId = "deleteAsset")
    @DeleteMapping("/organizations/{orgSlug}/assets/{assetRef}")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<Void> delete(@AssetRef Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Bulk delete (asset)", operationId = "bulkDeleteAsset")
    @PostMapping("/assets/bulk-delete")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<Void> bulkDelete(@Valid @RequestBody BulkIdsRequest req) {
        if (req.ids() == null || req.ids().isEmpty())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "ids must not be empty");
        service.bulkDelete(req.ids());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Orphan preview", operationId = "orphanPreview")
    @PostMapping("/assets/bulk-orphan-preview")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public List<AssetOrphanInfo> orphanPreview(@Valid @RequestBody BulkIdsRequest req) {
        return service.previewOrphans(req.ids()).stream()
            .map(row -> new AssetOrphanInfo(
                ((Number) row[0]).longValue(),
                (String) row[1],
                (String) row[2],
                (String) row[3]
            ))
            .toList();
    }

    @Operation(summary = "Merge (asset)", operationId = "mergeAsset")
    @PostMapping("/organizations/{orgSlug}/assets/{assetRef}/merge")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public AssetResponse merge(@AssetRef Long id, @Valid @RequestBody AssetMergeService.MergeRequest req) {
        service.assertAccess(id); // the target must share the source's org (enforced in merge)
        return AssetResponse.of(mergeSvc.merge(id, req));
    }

    @Operation(summary = "Find reachable", operationId = "findReachable")
    @GetMapping("/assets/reachable")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<AssetResponse> findReachable(
        @QueryRef(value = QueryRef.Kind.ORGANIZATION, required = true) Long orgId,
        @QueryRef(value = QueryRef.Kind.ASSET, name = "from", required = true) List<Long> fromIds,
        org.springframework.security.core.Authentication auth
    ) {
        orgScope.assertOrgAccess(auth, orgId);
        return relSvc.findReachable(orgId, fromIds).stream().map(AssetResponse::of).toList();
    }

    /** Assets + relationships within {@code maxHops} of a focus asset — for graph-view pickers. */
    @Operation(summary = "Neighborhood", operationId = "neighborhood")
    @GetMapping("/assets/neighborhood")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public AssetNeighborhoodDto neighborhood(
        @QueryRef(value = QueryRef.Kind.ORGANIZATION, required = true) Long orgId,
        @QueryRef(value = QueryRef.Kind.ASSET, required = true) Long assetId,
        @RequestParam(defaultValue = "4") int maxHops,
        org.springframework.security.core.Authentication auth
    ) {
        orgScope.assertOrgAccess(auth, orgId);
        return relSvc.findNeighborhood(orgId, assetId, maxHops);
    }

    // ── Relationships ─────────────────────────────────────────────────────
    // Reads are open to clients too: a caller sees a relationship only when it can see both
    // assets it joins (both ends in an accessible organization).

    @Operation(summary = "List relationships", operationId = "listRelationships")
    @GetMapping("/assets/relationships")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public List<AssetRelationshipDto> listRelationships(
        @QueryRef(QueryRef.Kind.ORGANIZATION) Long organizationId,
        @QueryRef(QueryRef.Kind.PROJECT) Long projectId,
        org.springframework.security.core.Authentication auth
    ) {
        if (projectId != null) {
            orgScope.assertProjectAccess(auth, projectId);
            return relSvc.listByProject(projectId, orgScope.accessibleOrgIds(auth));
        }
        if (organizationId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "organizationId or projectId is required");
        }
        orgScope.assertOrgAccess(auth, organizationId);
        return relSvc.listByOrganization(organizationId, orgScope.accessibleOrgIds(auth));
    }

    @Operation(summary = "List relationships", operationId = "listRelationshipsAsset")
    @GetMapping("/organizations/{orgSlug}/assets/{assetRef}/relationships")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public List<AssetRelationshipDetailDto> listRelationships(@AssetRef Long id) {
        service.assertAccess(id);
        return relSvc.listAllForAsset(id, orgScope.currentAccessibleOrgIds());
    }

    @Operation(summary = "Plugin asset types", operationId = "pluginAssetTypes")
    @GetMapping("/assets/types")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public com.martecyber.ares.assets.dto.AssetTypeCatalogDto pluginAssetTypes() {
        return new com.martecyber.ares.assets.dto.AssetTypeCatalogDto(
            AssetTypeRegistry.pluginTypes().stream()
                .map(t -> new com.martecyber.ares.assets.dto.AssetTypeCatalogDto.Type(t.spec().key(), t.spec().code(),
                    t.spec().label(), t.spec().icon(), t.spec().color(), t.active(), t.spec().fields()))
                .toList(),
            AssetTypeRegistry.pluginLinks().stream()
                .map(l -> new com.martecyber.ares.assets.dto.AssetTypeCatalogDto.Link(l.key(), l.label()))
                .toList());
    }

    @Operation(summary = "Link types (asset)", operationId = "linkTypesAsset")
    @GetMapping("/assets/link-types")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<com.martecyber.ares.assets.dto.AssetLinkTypeDto> linkTypes() {
        return relSvc.linkTypes();
    }

    @Operation(summary = "Add relationship", operationId = "addRelationship")
    @PostMapping("/organizations/{orgSlug}/assets/{assetRef}/relationships")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public AssetRelationshipDto addRelationship(
        @AssetRef Long id,
        @Valid @RequestBody CreateAssetRelationshipRequest req
    ) {
        service.get(id); // org access check; the target must share the org (enforced in create)
        AssetRelationshipDto dto = relSvc.create(id, req);
        scopeScheduler.scheduleForAsset(id);
        return dto;
    }

    @Operation(summary = "Remove relationship", operationId = "removeRelationship")
    @DeleteMapping("/organizations/{orgSlug}/assets/{assetRef}/relationships")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public void removeRelationship(
        @AssetRef Long id,
        @QueryRef(value = QueryRef.Kind.ASSET, name = "to", required = true) Long toAssetId,
        @RequestParam String linkType
    ) {
        service.get(id);
        relSvc.delete(id, toAssetId, linkType);
        scopeScheduler.scheduleForAsset(id);
    }

    // ── Tags ────────────────────────────────────────────────────────────────

    @Operation(summary = "Assign tag (asset)", operationId = "assignTagAsset")
    @PostMapping("/organizations/{orgSlug}/assets/{assetRef}/tags/{tagId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public AssetResponse assignTag(@AssetRef Long id, @PathVariable Long tagId) {
        return AssetResponse.of(service.assignTag(id, tagId));
    }

    @Operation(summary = "Unassign tag (asset)", operationId = "unassignTagAsset")
    @DeleteMapping("/organizations/{orgSlug}/assets/{assetRef}/tags/{tagId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public AssetResponse unassignTag(@AssetRef Long id, @PathVariable Long tagId) {
        return AssetResponse.of(service.unassignTag(id, tagId));
    }

    // ── Service visibility (service-type assets only) ─────────────────────

    @Operation(summary = "List visibility", operationId = "listVisibility")
    @GetMapping("/organizations/{orgSlug}/assets/{assetRef}/visibility")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<ServiceVisibilityDto> listVisibility(@AssetRef Long id) {
        Asset asset = service.get(id);
        if (!AssetType.SERVICE.equals(asset.getType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Visibility tracking is only available for SERVICE assets");
        }
        return visibilityRepo.findByServiceAssetIdOrderByLastSeenDesc(id).stream()
            .map(ServiceVisibilityDto::from).toList();
    }

    /**
     * Bulk aggregate visibility lookup for table rendering. Returns a map of
     * (assetId → "OPEN" | "FILTERED" | "CLOSED"). Asset IDs with no visibility
     * records are simply absent from the response.
     */
    @Operation(summary = "Visibility aggregates", operationId = "visibilityAggregates")
    @GetMapping("/assets/visibility-aggregates")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public Map<Long, String> visibilityAggregates(@RequestParam List<Long> ids) {
        if (ids == null || ids.isEmpty()) return Map.of();
        service.assertAccess(ids);
        Map<Long, String> out = new HashMap<>();
        for (Object[] row : visibilityRepo.aggregateByAssetIds(ids)) {
            out.put(((Number) row[0]).longValue(), (String) row[1]);
        }
        return out;
    }

    /**
     * Bulk lookup: for each SERVICE asset id, return the owning HOST asset
     * (service → interface → host chain). Services without a complete chain are
     * absent from the response.
     */
    @Operation(summary = "Service hosts", operationId = "serviceHosts")
    @GetMapping("/assets/service-hosts")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public Map<Long, ServiceHostDto> serviceHosts(@RequestParam List<Long> ids) {
        if (ids == null || ids.isEmpty()) return Map.of();
        service.assertAccess(ids);
        Map<Long, ServiceHostDto> out = new HashMap<>();
        for (Object[] row : service.findHostsForServices(ids)) {
            Long serviceId = ((Number) row[0]).longValue();
            Long hostId    = ((Number) row[1]).longValue();
            out.put(serviceId, new ServiceHostDto(hostId, (String) row[2], (String) row[3]));
        }
        return out;
    }

    // ── Tool sightings (all asset types) ─────────────────────────────────

    /** Project-context asset detail page only — see {@link AssetToolSighting#getProjectId()}'s
     *  own doc comment for why a project id is required here (never optional): the same asset can
     *  be linked to several different projects, and tool-level discovery provenance is exclusive
     *  to whichever project actually produced it. */
    @Operation(summary = "List tool sightings", operationId = "listToolSightings")
    @GetMapping("/organizations/{orgSlug}/assets/{assetRef}/tool-sightings")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<AssetToolSightingService.AssetToolSightingDto> listToolSightings(
            @AssetRef Long id, @QueryRef(value = QueryRef.Kind.PROJECT, required = true) Long projectId, org.springframework.security.core.Authentication auth) {
        orgScope.assertProjectAccess(auth, projectId);
        return sightingSvc.listByAssetAndProject(id, projectId);
    }

    /** The source tools' own ids for this asset (Tenable asset.id, CrowdStrike device_id, …) —
     *  staff-only, like tool sightings, since it reveals which tools the MSSP runs. */
    @Operation(summary = "List external ids", operationId = "listExternalIds")
    @GetMapping("/organizations/{orgSlug}/assets/{assetRef}/external-ids")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<AssetToolSightingService.ExternalIdDto> listExternalIds(@AssetRef Long id) {
        service.assertAccess(id);
        return sightingSvc.listExternalIds(id);
    }

    /** Organization-context asset detail page — which PROJECTS have discovered this asset, never
     *  which tool each one used (see {@link AssetToolSightingService#listProjectsForAsset}). */
    @Operation(summary = "List tool sighting projects", operationId = "listToolSightingProjects")
    @GetMapping("/organizations/{orgSlug}/assets/{assetRef}/tool-sighting-projects")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<AssetToolSightingService.ProjectSightingDto> listToolSightingProjects(
            @AssetRef Long id, @QueryRef(value = QueryRef.Kind.ORGANIZATION, required = true) Long organizationId, org.springframework.security.core.Authentication auth) {
        orgScope.assertOrgAccess(auth, organizationId);
        return sightingSvc.listProjectsForAsset(id, organizationId);
    }

    // ── HTTP Samples (web_endpoint only) ──────────────────────────────────

    @Operation(summary = "List http samples", operationId = "listHttpSamples")
    @GetMapping("/organizations/{orgSlug}/assets/{assetRef}/http-samples")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<WebEndpointHttpSampleDto> listHttpSamples(@AssetRef Long id) {
        service.assertAccess(id);
        return sampleSvc.listByEndpoint(id);
    }

    @Operation(summary = "Create http sample", operationId = "createHttpSample")
    @PostMapping("/organizations/{orgSlug}/assets/{assetRef}/http-samples")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public WebEndpointHttpSampleDto createHttpSample(
        @AssetRef Long id,
        @Valid @RequestBody CreateWebEndpointHttpSampleRequest req
    ) {
        service.assertAccess(id);
        return sampleSvc.create(id, req);
    }

    @Operation(summary = "Update http sample", operationId = "updateHttpSample")
    @PatchMapping("/organizations/{orgSlug}/assets/{assetRef}/http-samples/{sampleId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public WebEndpointHttpSampleDto updateHttpSample(
        @AssetRef Long id,
        @PathVariable Long sampleId,
        @Valid @RequestBody CreateWebEndpointHttpSampleRequest req
    ) {
        service.assertAccess(id); // the sample must belong to this asset (enforced in update)
        return sampleSvc.update(id, sampleId, req);
    }

    @Operation(summary = "Delete http sample", operationId = "deleteHttpSample")
    @DeleteMapping("/organizations/{orgSlug}/assets/{assetRef}/http-samples/{sampleId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public void deleteHttpSample(@AssetRef Long id, @PathVariable Long sampleId) {
        service.assertAccess(id);
        sampleSvc.delete(id, sampleId);
    }

    // ── Request records ───────────────────────────────────────────────────

    record CreateAssetRequest(
        @NotNull @com.fasterxml.jackson.annotation.JsonProperty("organization") @com.martecyber.ares.common.web.ByCode(com.martecyber.ares.common.web.QueryRef.Kind.ORGANIZATION) @io.swagger.v3.oas.annotations.media.Schema(type = "string", description = "Organization code") Long organizationId,
        String code,             // optional — auto-generated from type + identifier if absent
        @NotBlank String type,
        @NotBlank String identifier,
        String metadata,
        String hostSubtype,       // optional — only meaningful when type == "host"; defaults to "unknown"
        List<String> hostnames,   // optional — only meaningful when type == "host"
        String displayName        // optional user label, any type
    ) {}

    record UpdateAssetRequest(
        String type, String identifier, String metadata, String hostSubtype,
        List<String> hostnames,  // optional — only meaningful when type == "host"; full-list replace
        Boolean nameOverride,    // optional — only meaningful when type == "host"; null = don't touch
        String displayName       // optional user label, any type; null = don't touch, "" = clear
    ) {}

    record BulkIdsRequest(List<Long> ids) {}
    record AssetOrphanInfo(Long id, String identifier, String type, String code) {}
}
