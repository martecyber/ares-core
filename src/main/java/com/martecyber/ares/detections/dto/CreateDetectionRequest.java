package com.martecyber.ares.detections.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateDetectionRequest(
    @NotNull @com.fasterxml.jackson.annotation.JsonProperty("project") @com.martecyber.ares.common.web.ByCode(com.martecyber.ares.common.web.QueryRef.Kind.PROJECT) @io.swagger.v3.oas.annotations.media.Schema(type = "string", description = "Project code") Long projectId,
    @com.fasterxml.jackson.annotation.JsonProperty("asset") @com.martecyber.ares.common.web.ByCode(com.martecyber.ares.common.web.QueryRef.Kind.ASSET) @io.swagger.v3.oas.annotations.media.Schema(type = "string", description = "Asset code") Long assetId,
    @NotBlank String severity,
    @NotBlank String status,
    @NotBlank String title,
    String description,
    String rawData,
    String sourceType,
    String sourceTemplateId
) {}
