package com.martecyber.ares.findings;

/** What the API returns for a FindingStatus. */
public record FindingStatusResponse(
    Long id,
    String name,
    String description,
    boolean meansClosed
) {
    public static FindingStatusResponse of(FindingStatus e) {
        return e == null ? null : new FindingStatusResponse(
            e.getId(),
            e.getName(),
            e.getDescription(),
            e.isMeansClosed());
    }
}
