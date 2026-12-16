package com.martecyber.ares.findings.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;

public record CreateFindingRequest(
    @NotNull @com.fasterxml.jackson.annotation.JsonProperty("project") @com.martecyber.ares.common.web.ByCode(com.martecyber.ares.common.web.QueryRef.Kind.PROJECT) @io.swagger.v3.oas.annotations.media.Schema(type = "string", description = "Project code") Long projectId,
    @NotBlank String title,
    String severity,
    Long statusId,             // null → auto-selects "open"
    Long templateId,           // null → no template
    Boolean isDraft,           // null/true → draft (no code); false → assign code immediately
    List<@Valid FieldRequest> fields,
    List<@Valid ScoreRequest> scores,
    List<Long> referenceIds,
    @Valid AffectionRequest affection      // null → finding created with no affection yet
) {
    public record FieldRequest(
        @NotNull Long typeId,
        String fieldText
    ) {}

    public record ScoreRequest(
        @NotNull Long typeId,
        @NotNull BigDecimal score,
        String vector,
        Boolean isDefault,
        Long ssvcLeafNodeId
    ) {}

    public record AffectionRequest(
        String title,
        String description,
        @com.fasterxml.jackson.annotation.JsonProperty("affects") @com.martecyber.ares.common.web.ByCode(com.martecyber.ares.common.web.QueryRef.Kind.ASSET) @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(type = "string", description = "Asset code")) List<Long> affectsIds,
        @com.fasterxml.jackson.annotation.JsonProperty("detectedAt") @com.martecyber.ares.common.web.ByCode(com.martecyber.ares.common.web.QueryRef.Kind.ASSET) @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(type = "string", description = "Asset code")) List<Long> detectedAtIds
    ) {}
}
