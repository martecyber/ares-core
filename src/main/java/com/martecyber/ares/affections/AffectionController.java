package com.martecyber.ares.affections;

import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.martecyber.ares.common.web.AffectionRef;
import com.martecyber.ares.common.web.AssetRef;
import com.martecyber.ares.common.PagedResponse;
import com.martecyber.ares.findings.dto.FindingDto;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Tag(name = "Findings")
@RestController
@RequestMapping("/api/v1/organizations/{orgSlug}/projects/{projectRef}/findings/{findingRef}/affections/{affectionRef}")
public class AffectionController {

    private final AffectionService service;

    public AffectionController(AffectionService service) { this.service = service; }

    @Operation(summary = "Update affection", operationId = "updateAffection")
    @PatchMapping
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public FindingDto update(@AffectionRef Long id, @Valid @RequestBody AffectionUpdateRequest body) {
        return service.update(id, body.title(), body.description());
    }

    @Operation(summary = "Add detected at", operationId = "addDetectedAt")
    @PostMapping("/detected-at/{assetRef}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public FindingDto addDetectedAt(@AffectionRef Long id, @AssetRef Long assetId) {
        return service.addDetectedAt(id, assetId);
    }

    @Operation(summary = "Remove detected at", operationId = "removeDetectedAt")
    @DeleteMapping("/detected-at/{assetRef}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public FindingDto removeDetectedAt(@AffectionRef Long id, @AssetRef Long assetId) {
        return service.removeDetectedAt(id, assetId);
    }

    @Operation(summary = "Add affects (affection)", operationId = "addAffectsAffection")
    @PostMapping("/affects/{assetRef}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public FindingDto addAffects(@AffectionRef Long id, @AssetRef Long assetId) {
        return service.addAffects(id, assetId);
    }

    @Operation(summary = "Remove affects (affection)", operationId = "removeAffectsAffection")
    @DeleteMapping("/affects/{assetRef}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public FindingDto removeAffects(@AffectionRef Long id, @AssetRef Long assetId) {
        return service.removeAffects(id, assetId);
    }

    /**
     * Replaces the affects assets linked to a specific {@code detected_at} of
     * an affection. Body: {@code { "assetIds": [..] }} — empty list to clear.
     */
    @Operation(summary = "Set affects for detected", operationId = "setAffectsForDetected")
    @PutMapping("/detected-at/{detectedAssetRef}/affects")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public FindingDto setAffectsForDetected(@AffectionRef Long id,
                                             @AssetRef("detectedAssetRef") Long detectedAssetId,
                                             @Valid @RequestBody AffectedAssetsRequest body) {
        return service.setAffectsForDetected(id, detectedAssetId, body.assetIds() == null ? List.of() : body.assetIds());
    }

    @Operation(summary = "Add detection", operationId = "addDetection")
    @PostMapping("/detections/{detectionId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public FindingDto addDetection(@AffectionRef Long id, @PathVariable Long detectionId) {
        return service.addDetection(id, detectionId);
    }

    @Operation(summary = "Remove detection", operationId = "removeDetection")
    @DeleteMapping("/detections/{detectionId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public FindingDto removeDetection(@AffectionRef Long id, @PathVariable Long detectionId) {
        return service.removeDetection(id, detectionId);
    }

    @Operation(summary = "Update affect status", operationId = "updateAffectStatus")
    @PatchMapping("/affects/{assetRef}/status")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public FindingDto updateAffectStatus(@AffectionRef Long id, @AssetRef Long assetId,
                                         @Valid @RequestBody AffectStatusRequest body) {
        return service.updateAffectStatus(id, assetId, body.status(), body.note());
    }

    @Operation(summary = "Get affect history", operationId = "getAffectHistory")
    @GetMapping("/affects/{assetRef}/history")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public PagedResponse<AffectStatusHistoryDto> getAffectHistory(
            @AffectionRef Long id, @AssetRef Long assetId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return service.getAffectHistory(id, assetId, page, size);
    }

    @Operation(summary = "Delete affection", operationId = "deleteAffection")
    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public void delete(@AffectionRef Long id) {
        service.delete(id);
    }
}
