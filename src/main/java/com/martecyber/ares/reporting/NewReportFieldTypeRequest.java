package com.martecyber.ares.reporting;

import jakarta.validation.constraints.NotBlank;

/** A report field type to create. */
public record NewReportFieldTypeRequest(@NotBlank String name, @NotBlank String label, String description, Integer sortOrder, Boolean required) {}
