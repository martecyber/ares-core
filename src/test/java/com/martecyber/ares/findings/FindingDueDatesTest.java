package com.martecyber.ares.findings;

import com.martecyber.ares.organizations.Organization;
import com.martecyber.ares.organizations.OrganizationRepository;
import com.martecyber.ares.projects.Project;
import com.martecyber.ares.projects.ProjectRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FindingDueDatesTest {

    private final ProjectRepository projects = mock(ProjectRepository.class);
    private final OrganizationRepository organizations = mock(OrganizationRepository.class);
    private final FindingDueDates dueDates = new FindingDueDates(projects, organizations);

    private Finding finding(String severity) {
        Organization org = mock(Organization.class);
        when(org.getSettings()).thenReturn("{\"sla\":{\"high\":10,\"info\":0}}");
        when(projects.findById(any())).thenReturn(Optional.of(mock(Project.class)));
        when(organizations.findById(any())).thenReturn(Optional.of(org));
        Finding f = new Finding();
        f.setProjectId(1L);
        f.setSeverity(severity);
        f.setCreatedAt(OffsetDateTime.parse("2026-05-01T12:00:00Z"));
        return f;
    }

    @Test
    void countsTheSlaDaysFromCreation() {
        Finding f = finding("high");
        dueDates.refresh(f);
        assertThat(f.getDueDate()).isEqualTo(LocalDate.parse("2026-05-11"));
    }

    @Test
    void keepsADateAPersonSet() {
        Finding f = finding("high");
        f.setDueDate(LocalDate.parse("2026-09-09"));
        f.setDueDateManual(true);
        dueDates.refresh(f);
        assertThat(f.getDueDate()).isEqualTo(LocalDate.parse("2026-09-09"));
    }

    @Test
    void movesWithThePriority() {
        Finding f = finding("high");
        dueDates.refresh(f);
        f.setSeverity("critical");
        dueDates.refresh(f);
        assertThat(f.getDueDate()).isEqualTo(LocalDate.parse("2026-05-08"));
    }

    @Test
    void isEmptyWithoutAPriorityOrAnSla() {
        for (String severity : new String[] {null, "info"}) {
            Finding f = finding(severity);
            f.setDueDate(LocalDate.parse("2026-05-11"));
            dueDates.refresh(f);
            assertThat(f.getDueDate()).isNull();
        }
    }
}
