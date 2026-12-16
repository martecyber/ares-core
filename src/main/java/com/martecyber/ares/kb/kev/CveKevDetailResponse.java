package com.martecyber.ares.kb.kev;

/** What the API returns for a CveKevDetail. */
public record CveKevDetailResponse(
    Long id,
    String cveId,
    String source,
    String vendorProject,
    String product,
    String vulnerabilityName,
    String shortDescription,
    String requiredAction,
    java.time.LocalDate dueDate,
    java.time.LocalDate dateAdded,
    java.time.LocalDate cisaDateAdded,
    boolean knownRansomwareCampaignUse,
    Boolean reportedExploitedByCanaries,
    java.util.List<String> cwes,
    java.util.List<String> xdbUrls,
    java.util.List<String> reportedExploitationUrls,
    String notes,
    java.time.Instant syncedAt
) {
    public static CveKevDetailResponse of(CveKevDetail e) {
        return e == null ? null : new CveKevDetailResponse(
            e.getId(),
            e.getCveId(),
            e.getSource(),
            e.getVendorProject(),
            e.getProduct(),
            e.getVulnerabilityName(),
            e.getShortDescription(),
            e.getRequiredAction(),
            e.getDueDate(),
            e.getDateAdded(),
            e.getCisaDateAdded(),
            e.isKnownRansomwareCampaignUse(),
            e.getReportedExploitedByCanaries(),
            e.getCwes(),
            e.getXdbUrls(),
            e.getReportedExploitationUrls(),
            e.getNotes(),
            e.getSyncedAt());
    }
}
