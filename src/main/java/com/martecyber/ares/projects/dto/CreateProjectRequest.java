package com.martecyber.ares.projects.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record CreateProjectRequest(
    @NotNull @com.fasterxml.jackson.annotation.JsonProperty("organization") @com.martecyber.ares.common.web.ByCode(com.martecyber.ares.common.web.QueryRef.Kind.ORGANIZATION) @io.swagger.v3.oas.annotations.media.Schema(type = "string", description = "Organization code") Long organizationId,
    @NotBlank String name,
    Long typeId,
    String code,
    LocalDate startDate,
    LocalDate endDate,
    Long ownerUserId,
    String iterationCadence,
    boolean autoAdvanceIterations
) {}
