package com.martecyber.ares.kb.thirdparty;

/** What the API returns for a KbThirdPartyEntry. */
public record KbThirdPartyEntryResponse(
    Long id,
    String kind,
    String value,
    String category,
    String notes,
    boolean enabled,
    java.time.OffsetDateTime createdAt,
    java.time.OffsetDateTime updatedAt
) {
    public static KbThirdPartyEntryResponse of(KbThirdPartyEntry e) {
        return e == null ? null : new KbThirdPartyEntryResponse(
            e.getId(),
            e.getKind(),
            e.getValue(),
            e.getCategory(),
            e.getNotes(),
            e.isEnabled(),
            e.getCreatedAt(),
            e.getUpdatedAt());
    }
}
