package com.martecyber.ares.projects.dto;

import java.util.List;

public record LinkRetestFindingsRequest(@com.fasterxml.jackson.annotation.JsonProperty("findings") @com.martecyber.ares.common.web.ByCode(com.martecyber.ares.common.web.QueryRef.Kind.FINDING) @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(type = "string", description = "Finding code")) List<Long> findingIds) {}
