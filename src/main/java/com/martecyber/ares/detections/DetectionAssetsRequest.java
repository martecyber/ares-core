package com.martecyber.ares.detections;

/** The complete new list of affected assets. */
public record DetectionAssetsRequest(@com.fasterxml.jackson.annotation.JsonProperty("assets") @com.martecyber.ares.common.web.ByCode(com.martecyber.ares.common.web.QueryRef.Kind.ASSET) @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(type = "string", description = "Asset code")) java.util.List<Long> assetIds) {}
