package com.martecyber.ares.organizations.dto;

import jakarta.validation.constraints.NotNull;

/** {@code roleCode} defaults to MSSP_OPERATOR. */
public record AddOperatorRequest(@NotNull Long userId, String roleCode) {}
