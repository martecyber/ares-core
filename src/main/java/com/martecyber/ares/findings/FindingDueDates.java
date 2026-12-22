package com.martecyber.ares.findings;

import com.martecyber.ares.organizations.OrganizationRepository;
import com.martecyber.ares.organizations.OrganizationService;
import com.martecyber.ares.projects.ProjectRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Sets a finding's due date from its organization's SLA: creation date plus the days for its priority. A date a
 * person set is never changed. A finding with no priority yet, or one whose priority has no SLA, gets none.
 */
@Component
public class FindingDueDates {

    private final ProjectRepository projects;
    private final OrganizationRepository organizations;

    public FindingDueDates(ProjectRepository projects, OrganizationRepository organizations) {
        this.projects = projects;
        this.organizations = organizations;
    }

    /** Call when the finding is created, its priority changes or an override is cleared. */
    public void refresh(Finding finding) {
        if (finding.isDueDateManual()) return;
        finding.setDueDate(slaDate(finding));
    }

    private LocalDate slaDate(Finding finding) {
        if (finding.getSeverity() == null) return null;
        return projects.findById(finding.getProjectId())
            .flatMap(p -> organizations.findById(p.getOrganizationId()))
            .map(org -> {
                int days = OrganizationService.parseSla(org.getSettings()).forSeverity(finding.getSeverity());
                if (days <= 0) return null;
                OffsetDateTime created = finding.getCreatedAt() != null ? finding.getCreatedAt() : OffsetDateTime.now();
                return created.toLocalDate().plusDays(days);
            })
            .orElse(null);
    }
}
