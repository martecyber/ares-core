package com.martecyber.ares.dashboards;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Shipped definitions become templates once; afterwards they belong to the administrator. */
@SpringBootTest
@ActiveProfiles("dev")
@Transactional
class DashboardDefinitionImportIT {

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        int port = Integer.getInteger("AQL_IT_PG_PORT", 15432);
        String jdbcUrl = "jdbc:postgresql://localhost:" + port + "/ares";
        registry.add("spring.datasource.url", () -> jdbcUrl + "?currentSchema=ares");
        registry.add("spring.datasource.username", () -> "ares");
        registry.add("spring.datasource.password", () -> "ares");
        registry.add("spring.flyway.url", () -> jdbcUrl);
        registry.add("spring.flyway.user", () -> "ares");
        registry.add("spring.flyway.password", () -> "ares");
    }

    @Autowired DashboardDefinitionImporter importer;
    @Autowired DashboardRepository dashboards;
    @Autowired DashboardWidgetRepository widgets;
    @Autowired JdbcTemplate jdbc;

    private DashboardDefinitionImporter.Definition definition(int version, int width) throws Exception {
        return new ObjectMapper().readValue("""
            {"key":"it","version":%d,"level":"PROJECT","name":"Import IT",
             "defaultFor":[{"projectType":"ASSESS","primary":true}],
             "widgets":[{"type":"AQL_COUNT","x":0,"y":0,"w":%d,"h":2,"config":{"entity":"finding","aql":""}}]}
            """.formatted(version, width), DashboardDefinitionImporter.Definition.class);
    }

    private Long templateId() {
        return jdbc.queryForObject("SELECT template_id FROM ares.dashboard_template_import WHERE source_key = 'it-test:it'", Long.class);
    }

    private List<Integer> widths(Long id) {
        dashboards.flush();
        return widgets.findByDashboardId(id).stream().map(DashboardWidget::getWidth).toList();
    }

    @Test
    void builtInDefinitionsAreImportedAsDefaults() {
        List<String> names = jdbc.queryForList(
            "SELECT d.name FROM ares.dashboard_template_import i JOIN ares.dashboard d ON d.id = i.template_id "
                + "WHERE i.source_key LIKE 'core:%'", String.class);
        assertThat(names).contains("Overview", "My work", "Exposure", "Assessment", "Monitoring", "Triage");
    }

    @Test
    void newerVersionReplacesAnUntouchedTemplateOnlyAndDeletionSticks() throws Exception {
        importer.importDefinition("it-test", definition(1, 3));
        Long id = templateId();
        // the built-in Assessment dashboard already opens first for this type
        assertThat(jdbc.queryForObject("SELECT is_primary FROM ares.dashboard_template_default WHERE template_id = ?",
            Boolean.class, id)).isFalse();

        importer.importDefinition("it-test", definition(2, 4));
        assertThat(widths(id)).containsExactly(4);

        jdbc.update("UPDATE ares.dashboard_widget SET width = 6 WHERE dashboard_id = ?", id);
        widgets.findByDashboardId(id).forEach(w -> w.setWidth(6));
        importer.importDefinition("it-test", definition(3, 5));
        assertThat(widths(id)).containsExactly(6);

        dashboards.deleteById(id);
        dashboards.flush();
        importer.importDefinition("it-test", definition(4, 2));
        assertThat(dashboards.findByLevelAndIsTemplateTrueAndNameIgnoreCase(DashboardLevel.PROJECT, "Import IT")).isEmpty();
    }
}
