package com.martecyber.ares.detections;

import jakarta.validation.constraints.NotBlank;

/** New status of a detection. */
public record DetectionStatusRequest(@NotBlank String status, String note) {}
