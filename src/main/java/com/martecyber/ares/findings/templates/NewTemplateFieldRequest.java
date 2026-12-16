package com.martecyber.ares.findings.templates;

import jakarta.validation.constraints.NotNull;

/** A field to add to a template. */
public record NewTemplateFieldRequest(@NotNull Long typeId, String fieldText) {}
