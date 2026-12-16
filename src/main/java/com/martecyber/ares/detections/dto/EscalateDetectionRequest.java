package com.martecyber.ares.detections.dto;

import jakarta.validation.constraints.NotBlank;

public record EscalateDetectionRequest(
    @NotBlank String mode,       // "new_finding" | "existing_finding"
    @com.fasterxml.jackson.annotation.JsonProperty("finding") @com.martecyber.ares.common.web.ByCode(com.martecyber.ares.common.web.QueryRef.Kind.FINDING) @io.swagger.v3.oas.annotations.media.Schema(type = "string", description = "Finding code") Long findingId,               // required when mode=existing_finding
    String title,                 // required when mode=new_finding
    String severity,              // optional when mode=new_finding (falls back to detection severity)
    @com.fasterxml.jackson.annotation.JsonProperty("project") @com.martecyber.ares.common.web.ByCode(com.martecyber.ares.common.web.QueryRef.Kind.PROJECT) @io.swagger.v3.oas.annotations.media.Schema(type = "string", description = "Project code") Long projectId,            // required when mode=new_finding
    @com.fasterxml.jackson.annotation.JsonProperty("asset") @com.martecyber.ares.common.web.ByCode(com.martecyber.ares.common.web.QueryRef.Kind.ASSET) @io.swagger.v3.oas.annotations.media.Schema(type = "string", description = "Asset code") Long assetId                  // optional: asset to attach to the occurrence
) {}
