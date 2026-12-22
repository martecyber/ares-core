package com.martecyber.ares.findings;

import com.martecyber.ares.organizations.OrganizationRepository;
import com.martecyber.ares.organizations.OrganizationService;
import com.martecyber.ares.projects.ProjectRepository;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;

/**
 * Fills a finding's due date from its organization's SLA: creation date plus the days for its priority. A date that
 * is already there, set by a person or filled earlier, is never changed. A finding with no priority yet, or one whose
 * priority has no SLA, gets none.
 */
@Component
public class FindingDueDates {

    private final ProjectRepository projects;
    private final OrganizationRepository organizations;

    public FindingDueDates(ProjectRepository projects, OrganizationRepository organizations) {
        this.projects = projects;
        this.organizations = organizations;
    }

    public void fill(Finding finding) {
        if (finding.getDueDate() != null || finding.getSeverity() == null) return;
        projects.findById(finding.getProjectId())
            .flatMap(p -> organizations.findById(p.getOrganizationId()))
            .ifPresent(org -> {
                int days = OrganizationService.parseSla(org.getSettings()).forSeverity(finding.getSeverity());
                if (days <= 0) return;
                OffsetDateTime created = finding.getCreatedAt() != null ? finding.getCreatedAt() : OffsetDateTime.now();
                finding.setDueDate(created.toLocalDate().plusDays(days));
            });
    }
}
