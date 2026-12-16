package com.martecyber.ares.assets.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateAssetRelationshipRequest(
    @NotNull @com.fasterxml.jackson.annotation.JsonProperty("to") @com.martecyber.ares.common.web.ByCode(com.martecyber.ares.common.web.QueryRef.Kind.ASSET) @io.swagger.v3.oas.annotations.media.Schema(type = "string", description = "Asset code") Long toAssetId,
    @NotBlank String linkType
) {}
