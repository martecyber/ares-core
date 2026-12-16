package com.martecyber.ares.reporting;

import jakarta.validation.constraints.NotBlank;

/** A text template for a report field. */
public record NewFieldTemplateRequest(@NotBlank String name, String content, Boolean isDefault) {}
