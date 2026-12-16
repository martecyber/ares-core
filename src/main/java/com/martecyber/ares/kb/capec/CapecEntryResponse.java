package com.martecyber.ares.kb.capec;

/** What the API returns for a CapecEntry. */
public record CapecEntryResponse(
    Long id,
    String capecId,
    String code,
    String name,
    String abstraction,
    String status,
    String description,
    String extendedDescription,
    String typicalSeverity,
    String likelihoodOfAttack,
    java.util.List<String> prerequisites,
    java.util.List<String> mitigations,
    java.util.List<com.martecyber.ares.kb.capec.CapecEntry.Consequence> consequences,
    java.util.List<String> relatedCweIds,
    java.util.List<String> relatedAttackTechniqueIds,
    java.util.List<String> parentCapecIds,
    java.util.List<String> childCapecIds,
    java.util.List<String> domains,
    java.util.List<com.martecyber.ares.kb.capec.CapecEntry.AttackStep> executionFlow,
    java.util.List<com.martecyber.ares.kb.capec.CapecEntry.RelatedPattern> relatedAttackPatterns,
    java.util.List<com.martecyber.ares.kb.capec.CapecEntry.Reference> references,
    java.time.Instant syncedAt,
    String sourceVersion
) {
    public static CapecEntryResponse of(CapecEntry e) {
        return e == null ? null : new CapecEntryResponse(
            e.getId(),
            e.getCapecId(),
            e.getCode(),
            e.getName(),
            e.getAbstraction(),
            e.getStatus(),
            e.getDescription(),
            e.getExtendedDescription(),
            e.getTypicalSeverity(),
            e.getLikelihoodOfAttack(),
            e.getPrerequisites(),
            e.getMitigations(),
            e.getConsequences(),
            e.getRelatedCweIds(),
            e.getRelatedAttackTechniqueIds(),
            e.getParentCapecIds(),
            e.getChildCapecIds(),
            e.getDomains(),
            e.getExecutionFlow(),
            e.getRelatedAttackPatterns(),
            e.getReferences(),
            e.getSyncedAt(),
            e.getSourceVersion());
    }
}
