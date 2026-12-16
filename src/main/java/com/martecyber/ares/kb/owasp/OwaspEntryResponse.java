package com.martecyber.ares.kb.owasp;

/** What the API returns for a OwaspEntry. */
public record OwaspEntryResponse(
    Long id,
    String owaspId,
    int year,
    int rank,
    String name,
    String description,
    java.util.List<String> cwes,
    java.util.List<String> preventions,
    java.time.Instant syncedAt
) {
    public static OwaspEntryResponse of(OwaspEntry e) {
        return e == null ? null : new OwaspEntryResponse(
            e.getId(),
            e.getOwaspId(),
            e.getYear(),
            e.getRank(),
            e.getName(),
            e.getDescription(),
            e.getCwes(),
            e.getPreventions(),
            e.getSyncedAt());
    }
}
