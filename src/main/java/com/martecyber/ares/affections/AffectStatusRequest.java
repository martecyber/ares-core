package com.martecyber.ares.affections;

import jakarta.validation.constraints.NotBlank;

/** New status of an affected asset. */
public record AffectStatusRequest(@NotBlank String status, String note) {}
