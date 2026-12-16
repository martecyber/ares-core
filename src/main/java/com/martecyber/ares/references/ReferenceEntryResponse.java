package com.martecyber.ares.references;

/** What the API returns for a ReferenceEntry. */
public record ReferenceEntryResponse(
    Long id,
    String title,
    String description,
    Long catalogId,
    String url,
    String faviconUrl
) {
    public static ReferenceEntryResponse of(ReferenceEntry e) {
        return e == null ? null : new ReferenceEntryResponse(
            e.getId(),
            e.getTitle(),
            e.getDescription(),
            e.getCatalogId(),
            e.getUrl(),
            e.getFaviconUrl());
    }
}
