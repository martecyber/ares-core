package com.martecyber.ares.kb.attack;

/** What the API returns for a AttackTechnique. */
public record AttackTechniqueResponse(
    Long id,
    String stixId,
    String attackId,
    String name,
    String description,
    String matrix,
    boolean subtechnique,
    java.util.List<String> tactics,
    java.util.List<String> platforms,
    java.util.List<String> dataSources,
    String detection,
    java.util.List<String> permissionsRequired,
    boolean deprecated,
    boolean revoked,
    java.time.Instant syncedAt,
    java.util.List<com.martecyber.ares.kb.attack.AttackTechnique.Reference> references
) {
    public static AttackTechniqueResponse of(AttackTechnique e) {
        return e == null ? null : new AttackTechniqueResponse(
            e.getId(),
            e.getStixId(),
            e.getAttackId(),
            e.getName(),
            e.getDescription(),
            e.getMatrix(),
            e.isSubtechnique(),
            e.getTactics(),
            e.getPlatforms(),
            e.getDataSources(),
            e.getDetection(),
            e.getPermissionsRequired(),
            e.isDeprecated(),
            e.isRevoked(),
            e.getSyncedAt(),
            e.getReferences());
    }
}
