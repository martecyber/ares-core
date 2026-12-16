package com.martecyber.ares.kb.cve;

/** What the API returns for a CveEntry. */
public record CveEntryResponse(
    Long id,
    String cveId,
    String state,
    String description,
    Double cvssScore,
    String cvssVector,
    String cvssVersion,
    String severity,
    java.util.List<String> cwes,
    java.time.Instant publishedAt,
    java.time.Instant lastModifiedAt,
    java.time.Instant syncedAt,
    boolean kevListed,
    java.time.LocalDate kevDateAdded,
    boolean vulncheckKevListed,
    java.time.LocalDate vulncheckKevDateAdded,
    boolean anyKevListed,
    int exploitCount,
    java.util.List<com.martecyber.ares.kb.cve.CveEntry.Reference> references,
    java.util.List<com.martecyber.ares.kb.cve.CveEntry.AffectedProduct> affectedProducts,
    java.util.List<com.martecyber.ares.kb.cve.CveEntry.CvssScore> cvssScores,
    com.martecyber.ares.kb.cve.CveEntry.SsvcAssessment ssvc
) {
    public static CveEntryResponse of(CveEntry e) {
        return e == null ? null : new CveEntryResponse(
            e.getId(),
            e.getCveId(),
            e.getState(),
            e.getDescription(),
            e.getCvssScore(),
            e.getCvssVector(),
            e.getCvssVersion(),
            e.getSeverity(),
            e.getCwes(),
            e.getPublishedAt(),
            e.getLastModifiedAt(),
            e.getSyncedAt(),
            e.isKevListed(),
            e.getKevDateAdded(),
            e.isVulncheckKevListed(),
            e.getVulncheckKevDateAdded(),
            e.isAnyKevListed(),
            e.getExploitCount(),
            e.getReferences(),
            e.getAffectedProducts(),
            e.getCvssScores(),
            e.getSsvc());
    }
}
