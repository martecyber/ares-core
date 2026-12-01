package com.martecyber.ares.detections;

/** A status change originated inside Ares (analyst or workflow), as opposed to one imported from
 *  the source tool — only these are written back, so an import never echoes to its own source. */
public record DetectionStatusChangedByUserEvent(Long detectionId) {}
