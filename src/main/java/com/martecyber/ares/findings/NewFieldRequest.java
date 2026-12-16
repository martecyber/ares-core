package com.martecyber.ares.findings;

import jakarta.validation.constraints.NotNull;

/** A field to add to a finding. */
public record NewFieldRequest(@NotNull Long typeId, String fieldText) {}
