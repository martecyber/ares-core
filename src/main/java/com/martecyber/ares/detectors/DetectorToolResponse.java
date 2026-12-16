package com.martecyber.ares.detectors;

/** What the API returns for a DetectorTool. */
public record DetectorToolResponse(
    Long id,
    String name,
    String description
) {
    public static DetectorToolResponse of(DetectorTool e) {
        return e == null ? null : new DetectorToolResponse(
            e.getId(),
            e.getName(),
            e.getDescription());
    }
}
