package com.martecyber.ares.assets;

/** What the API returns for a Asset. */
public record AssetResponse(
    Long id,
    String code,
    Long organizationId,
    String type,
    String identifier,
    java.time.OffsetDateTime createdAt,
    java.time.OffsetDateTime updatedAt,
    String metadata,
    String hostSubtype,
    java.util.List<String> hostnames,
    boolean nameOverride,
    String displayName,
    boolean thirdParty,
    java.util.List<com.martecyber.ares.tags.TagDto> tags
) {
    public static AssetResponse of(Asset e) {
        return e == null ? null : new AssetResponse(
            e.getId(),
            e.getCode(),
            e.getOrganizationId(),
            e.getType(),
            e.getIdentifier(),
            e.getCreatedAt(),
            e.getUpdatedAt(),
            e.getMetadata(),
            e.getHostSubtype(),
            e.getHostnames(),
            e.isNameOverride(),
            e.getDisplayName(),
            e.isThirdParty(),
            e.getTags());
    }
}
