package com.martecyber.ares.projects;

import jakarta.validation.constraints.NotBlank;

/** Scope status to force on an asset. */
public record ScopeOverrideRequest(@NotBlank String status) {}
