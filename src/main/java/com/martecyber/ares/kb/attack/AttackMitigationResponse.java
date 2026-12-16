package com.martecyber.ares.kb.attack;

/** What the API returns for a AttackMitigation. */
public record AttackMitigationResponse(
    Long id,
    String stixId,
    String attackId,
    String name,
    String description,
    String matrix,
    boolean deprecated,
    java.time.Instant syncedAt
) {
    public static AttackMitigationResponse of(AttackMitigation e) {
        return e == null ? null : new AttackMitigationResponse(
            e.getId(),
            e.getStixId(),
            e.getAttackId(),
            e.getName(),
            e.getDescription(),
            e.getMatrix(),
            e.isDeprecated(),
            e.getSyncedAt());
    }
}
