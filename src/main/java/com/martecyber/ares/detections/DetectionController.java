package com.martecyber.ares.detections;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.martecyber.ares.common.web.QueryRef;
import com.martecyber.ares.common.PagedResponse;
import com.martecyber.ares.detections.dto.CreateDetectionRequest;
import com.martecyber.ares.detections.dto.CreateDetectionHttpSampleRequest;
import com.martecyber.ares.detections.dto.DetectionDto;
import com.martecyber.ares.detections.dto.DetectionAffectionDto;
import com.martecyber.ares.detections.dto.DetectionHttpSampleDto;
import com.martecyber.ares.detections.dto.EscalateBatchRequest;
import com.martecyber.ares.detections.dto.EscalateDetectionRequest;
import com.martecyber.ares.detections.dto.EscalationResultDto;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Tag(name = "Detections")
@RestController
@RequestMapping("/api/v1/detections")
public class DetectionController {

    private final DetectionService svc;
    private final DetectionHttpSampleService httpSampleSvc;

    public DetectionController(DetectionService svc, DetectionHttpSampleService httpSampleSvc) {
        this.svc = svc;
        this.httpSampleSvc = httpSampleSvc;
    }

    @Operation(summary = "List detections", operationId = "listDetections")
    @GetMapping
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public PagedResponse<DetectionDto> list(
        @QueryRef(QueryRef.Kind.PROJECT) Long projectId,
        @QueryRef(QueryRef.Kind.ASSET) java.util.List<Long> assetId,
        @RequestParam(required = false) java.util.List<String> severity,
        @RequestParam(required = false) java.util.List<String> status,
        @RequestParam(required = false) java.util.List<String> sourceType,
        @RequestParam(required = false) String q,
        @RequestParam(required = false) String aql,
        @RequestParam(required = false) String sortBy,
        @RequestParam(required = false) String sortDir,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "100") int size
    ) {
        // When aql is present, discrete filter params (assetId/severity/status/sourceType/q) are
        // ignored rather than merged — combining two independent filtering modes invites
        // confusing double-filtering bugs (AQL implementation plan, Phase 1 API design).
        if (aql != null && !aql.isBlank()) {
            return PagedResponse.of(svc.listByAql(projectId, aql, sortBy, sortDir, page, size));
        }
        return PagedResponse.of(svc.list(projectId, assetId, severity, status, sourceType, q, sortBy, sortDir, page, size));
    }

    @Operation(summary = "Sources (detection)", operationId = "sourcesDetection")
    @GetMapping("/sources")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public java.util.List<String> sources(@QueryRef(value = QueryRef.Kind.PROJECT, required = true) Long projectId) {
        return svc.listSources(projectId);
    }

    @Operation(summary = "Detection assets", operationId = "detectionAssets")
    @GetMapping("/assets")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public java.util.List<DetectionService.AssetRef> detectionAssets(@QueryRef(value = QueryRef.Kind.PROJECT, required = true) Long projectId) {
        return svc.listDetectionAssets(projectId);
    }

    @Operation(summary = "Get detection", operationId = "getDetection")
    @GetMapping("/{detectionId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public DetectionDto get(@PathVariable("detectionId") Long id) { return svc.get(id); }

    @Operation(summary = "Create detection", operationId = "createDetection")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public DetectionDto create(@Valid @RequestBody CreateDetectionRequest req) { return svc.create(req); }

    @Operation(summary = "Update status (detection)", operationId = "updateStatusDetection")
    @PatchMapping("/{detectionId}/status")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public DetectionDto updateStatus(@PathVariable("detectionId") Long id, @Valid @RequestBody DetectionStatusRequest body) {
        return svc.updateStatus(id, body.status(), body.note());
    }

    @Operation(summary = "History (detection)", operationId = "historyDetection")
    @GetMapping("/{detectionId}/history")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public PagedResponse<com.martecyber.ares.detections.dto.DetectionStatusHistoryDto> history(
            @PathVariable("detectionId") Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return svc.getHistory(id, page, size);
    }

    /**
     * Replaces the full list of affected assets for the detection. Body:
     * {@code { "assetIds": [1, 2, 3] }} — pass an empty list to clear.
     * Assets must belong to the same project as the detection.
     */
    @Operation(summary = "Set affected assets", operationId = "setAffectedAssets")
    @PutMapping("/{detectionId}/affected-assets")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public DetectionDto setAffectedAssets(@PathVariable("detectionId") Long id,
                                           @Valid @RequestBody DetectionAssetsRequest body) {
        return svc.replaceAffectedAssets(id, body.assetIds() == null ? List.of() : body.assetIds());
    }

    @Operation(summary = "Escalate (detection)", operationId = "escalateDetection")
    @PostMapping("/{detectionId}/escalate")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public DetectionDto escalate(@PathVariable("detectionId") Long id,
                                  @Valid @RequestBody EscalateDetectionRequest req) {
        return svc.escalate(id, req);
    }

    /** Multi-detection, existing-or-new-affection escalation — see {@link EscalateBatchRequest}. */
    @Operation(summary = "Escalate batch", operationId = "escalateBatch")
    @PostMapping("/escalate-batch")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public EscalationResultDto escalateBatch(@Valid @RequestBody EscalateBatchRequest req) {
        return svc.escalateBatch(req);
    }

    @Operation(summary = "Affections (detection)", operationId = "affectionsDetection")
    @GetMapping("/{detectionId}/affections")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public List<DetectionAffectionDto> affections(@PathVariable("detectionId") Long id) {
        return svc.getAffections(id);
    }

    @Operation(summary = "Delete detection", operationId = "deleteDetection")
    @DeleteMapping("/{detectionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public void delete(@PathVariable("detectionId") Long id) {
        svc.get(id); // access check
        svc.delete(id);
    }

    // ── Tags ────────────────────────────────────────────────────────────────

    @Operation(summary = "Assign tag (detection)", operationId = "assignTagDetection")
    @PostMapping("/{detectionId}/tags/{tagId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public DetectionDto assignTag(@PathVariable("detectionId") Long id, @PathVariable Long tagId) {
        return svc.assignTag(id, tagId);
    }

    @Operation(summary = "Unassign tag (detection)", operationId = "unassignTagDetection")
    @DeleteMapping("/{detectionId}/tags/{tagId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public DetectionDto unassignTag(@PathVariable("detectionId") Long id, @PathVariable Long tagId) {
        return svc.unassignTag(id, tagId);
    }

    // ── HTTP request/response samples ───────────────────────────────────────────

    @Operation(summary = "List http samples", operationId = "listHttpSamplesDetection")
    @GetMapping("/{detectionId}/http-samples")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public List<DetectionHttpSampleDto> listHttpSamples(@PathVariable("detectionId") Long id) {
        return httpSampleSvc.listByDetection(id);
    }

    @Operation(summary = "Create http sample", operationId = "createHttpSampleDetection")
    @PostMapping("/{detectionId}/http-samples")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public DetectionHttpSampleDto createHttpSample(@PathVariable("detectionId") Long id,
                                                   @Valid @RequestBody CreateDetectionHttpSampleRequest req) {
        svc.get(id); // access check
        return httpSampleSvc.create(id, req);
    }

    @Operation(summary = "Update http sample", operationId = "updateHttpSampleDetection")
    @PatchMapping("/{detectionId}/http-samples/{sampleId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public DetectionHttpSampleDto updateHttpSample(@PathVariable("detectionId") Long id,
                                                   @PathVariable Long sampleId,
                                                   @Valid @RequestBody CreateDetectionHttpSampleRequest req) {
        svc.get(id); // access check; the sample must belong to this detection (enforced in update)
        return httpSampleSvc.update(id, sampleId, req);
    }

    @Operation(summary = "Delete http sample", operationId = "deleteHttpSampleDetection")
    @DeleteMapping("/{detectionId}/http-samples/{sampleId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public void deleteHttpSample(@PathVariable("detectionId") Long id, @PathVariable Long sampleId) {
        svc.get(id); // access check
        httpSampleSvc.delete(id, sampleId);
    }
}
