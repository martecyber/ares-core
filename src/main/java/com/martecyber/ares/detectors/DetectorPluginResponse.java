package com.martecyber.ares.detectors;

/** What the API returns for a DetectorPlugin. */
public record DetectorPluginResponse(
    Long id,
    String code,
    Long toolId
) {
    public static DetectorPluginResponse of(DetectorPlugin e) {
        return e == null ? null : new DetectorPluginResponse(
            e.getId(),
            e.getCode(),
            e.getToolId());
    }
}
