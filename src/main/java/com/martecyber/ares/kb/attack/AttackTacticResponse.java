package com.martecyber.ares.kb.attack;

/** What the API returns for a AttackTactic. */
public record AttackTacticResponse(
    Long id,
    String stixId,
    String attackId,
    String name,
    String description,
    String shortName,
    String matrix,
    Integer order,
    java.time.Instant syncedAt
) {
    public static AttackTacticResponse of(AttackTactic e) {
        return e == null ? null : new AttackTacticResponse(
            e.getId(),
            e.getStixId(),
            e.getAttackId(),
            e.getName(),
            e.getDescription(),
            e.getShortName(),
            e.getMatrix(),
            e.getOrder(),
            e.getSyncedAt());
    }
}
