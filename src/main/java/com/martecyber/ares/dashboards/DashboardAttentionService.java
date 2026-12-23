package com.martecyber.ares.dashboards;

import com.martecyber.ares.projects.MonitorIterationHelper;
import com.martecyber.ares.users.OrgScopeService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/** Cross-client figures for the platform widgets, limited to the organizations the caller can see. */
@Service
public class DashboardAttentionService {

    public record UntriagedRow(Long organizationId, Long projectId, String projectName, long p0, long p1) {}

    public enum DeadlineKind { OVERDUE, APPROVAL, ENDING }

    /** {@code date} is the project's end date; {@code iteration} the one waiting to be left, for APPROVAL. */
    public record DeadlineRow(Long organizationId, Long projectId, String organizationName, String projectName,
                              DeadlineKind kind, LocalDate date, String iteration) {}

    static final int ENDING_WINDOW_DAYS = 14;

    /** Projects still being worked on: of an active client, not completed, and not in a closing status. */
    private static final String OPEN_PROJECTS = """
        FROM ares.project p
        JOIN ares.organization o ON o.id = p.organization_id AND o.status = 'active'
        WHERE p.completed_at IS NULL
          AND NOT COALESCE((SELECT s.means_closed FROM ares.project_status_history h
                            JOIN ares.project_status s ON s.id = h.status_id
                            WHERE h.project_id = p.id ORDER BY h.changed_at DESC LIMIT 1), FALSE)""";

    private final JdbcTemplate jdbc;
    private final OrgScopeService orgScope;

    public DashboardAttentionService(JdbcTemplate jdbc, OrgScopeService orgScope) {
        this.jdbc = jdbc;
        this.orgScope = orgScope;
    }

    /** Detections nobody has looked at yet with priority P0 or P1, per project. */
    public List<UntriagedRow> untriaged() {
        Set<Long> visible = visibleOrgs();
        return jdbc.query("""
            SELECT p.organization_id, p.id, p.name,
                   count(*) FILTER (WHERE d.priority = 0) AS p0, count(*) FILTER (WHERE d.priority = 1) AS p1
            FROM ares.detection d
            JOIN ares.project p ON p.id = d.project_id
            JOIN ares.organization o ON o.id = p.organization_id AND o.status = 'active'
            WHERE d.status = 'new' AND d.priority IN (0, 1)
            GROUP BY p.organization_id, p.id, p.name
            ORDER BY p0 DESC, p1 DESC, p.name""",
            (rs, i) -> new UntriagedRow(rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getLong(4), rs.getLong(5)))
            .stream().filter(r -> visible == null || visible.contains(r.organizationId())).toList();
    }

    /** Overdue first (longest first), then iterations awaiting approval, then what ends soon. */
    public List<DeadlineRow> deadlines() {
        Set<Long> visible = visibleOrgs();
        LocalDate today = LocalDate.now();
        List<DeadlineRow> rows = new ArrayList<>(jdbc.query(
            "SELECT p.organization_id, p.id, o.name, p.name, p.end_date " + OPEN_PROJECTS
                + " AND p.end_date <= ?",
            (rs, i) -> {
                LocalDate end = rs.getObject(5, LocalDate.class);
                return new DeadlineRow(rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getString(4),
                    end.isBefore(today) ? DeadlineKind.OVERDUE : DeadlineKind.ENDING, end, null);
            }, today.plusDays(ENDING_WINDOW_DAYS)));

        jdbc.query("SELECT p.organization_id, p.id, o.name, p.name, p.iteration_cadence, p.active_iteration_label "
                + OPEN_PROJECTS
                + " AND p.iteration_cadence IS NOT NULL AND p.active_iteration_label IS NOT NULL"
                + " AND NOT p.auto_advance_iterations",
            rs -> {
                String active = rs.getString(6);
                if (!active.equals(MonitorIterationHelper.computeLabel(rs.getString(5), today))) {
                    rows.add(new DeadlineRow(rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getString(4),
                        DeadlineKind.APPROVAL, null, active));
                }
            });

        rows.sort(Comparator.comparing(DeadlineRow::kind)
            .thenComparing(DeadlineRow::date, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(DeadlineRow::projectName));
        return visible == null ? rows : rows.stream().filter(r -> visible.contains(r.organizationId())).toList();
    }

    private Set<Long> visibleOrgs() {
        return orgScope.accessibleOrgIds(SecurityContextHolder.getContext().getAuthentication());
    }
}
