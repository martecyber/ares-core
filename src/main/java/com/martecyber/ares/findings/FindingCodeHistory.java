package com.martecyber.ares.findings;

import jakarta.persistence.*;

import java.time.OffsetDateTime;

/** A code a finding used to have, so that links and reports quoting it can still be resolved. */
@Entity
@Table(name = "finding_code_history", schema = "ares")
public class FindingCodeHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "finding_id", nullable = false)
    private Long findingId;

    @Column(nullable = false, length = 70)
    private String code;

    @Column(name = "replaced_at", nullable = false)
    private OffsetDateTime replacedAt;

    protected FindingCodeHistory() {}

    public FindingCodeHistory(Long findingId, String code, OffsetDateTime replacedAt) {
        this.findingId = findingId;
        this.code = code;
        this.replacedAt = replacedAt;
    }

    public Long getFindingId() { return findingId; }
    public String getCode() { return code; }
}
