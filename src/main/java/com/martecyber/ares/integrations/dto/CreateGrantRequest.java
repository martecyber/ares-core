package com.martecyber.ares.integrations.dto;

import jakarta.validation.constraints.NotNull;
import java.util.List;

public record CreateGrantRequest(
    @NotNull @com.fasterxml.jackson.annotation.JsonProperty("organization") @com.martecyber.ares.common.web.ByCode(com.martecyber.ares.common.web.QueryRef.Kind.ORGANIZATION) @io.swagger.v3.oas.annotations.media.Schema(type = "string", description = "Organization code") Long organizationId,
    /** Null = org-wide. Non-null = restricted to this project. */
    @com.fasterxml.jackson.annotation.JsonProperty("project") @com.martecyber.ares.common.web.ByCode(com.martecyber.ares.common.web.QueryRef.Kind.PROJECT) @io.swagger.v3.oas.annotations.media.Schema(type = "string", description = "Project code") Long projectId,
    /** e.g. ["SYNC_ASSETS", "SYNC_VULNS"] */
    List<String> capabilities,
    /** Tenable MSSP only: child container UUID of the managed account to sync. */
    String accountId,
    /** Tenable MSSP only: readable name of the managed account (stored for display). */
    String accountName,
    /** Greenbone/OpenVAS only: GVM task UUID this grant syncs/launches. */
    String taskId,
    /** Greenbone/OpenVAS only: readable name of the GVM task (stored for display). */
    String taskName
) {}
