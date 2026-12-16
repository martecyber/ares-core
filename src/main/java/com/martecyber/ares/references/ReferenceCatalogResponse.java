package com.martecyber.ares.references;

/** What the API returns for a ReferenceCatalog. */
public record ReferenceCatalogResponse(
    Long id,
    String code,
    String title,
    String metadata
) {
    public static ReferenceCatalogResponse of(ReferenceCatalog e) {
        return e == null ? null : new ReferenceCatalogResponse(
            e.getId(),
            e.getCode(),
            e.getTitle(),
            e.getMetadata());
    }
}
