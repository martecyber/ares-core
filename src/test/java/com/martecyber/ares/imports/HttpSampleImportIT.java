package com.martecyber.ares.imports;

import com.martecyber.ares.assets.AssetType;
import com.martecyber.ares.detections.DetectionHttpSample;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Request/response captured by an importer must be stored on the detection. Not
 * {@code @Transactional}: the import commits for real, exactly as in production, so the test
 * creates its own organization and project and removes them afterwards.
 */
@SpringBootTest
@ActiveProfiles("dev")
class HttpSampleImportIT {

    private static final int PORT = Integer.getInteger("AQL_IT_PG_PORT", 15432);

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        String jdbcUrl = "jdbc:postgresql://localhost:" + PORT + "/ares";
        registry.add("spring.datasource.url", () -> jdbcUrl + "?currentSchema=ares");
        registry.add("spring.datasource.username", () -> "ares");
        registry.add("spring.datasource.password", () -> "ares");
        registry.add("spring.flyway.url", () -> jdbcUrl);
        registry.add("spring.flyway.user", () -> "ares");
        registry.add("spring.flyway.password", () -> "ares");
    }

    @Autowired private ImportService importService;

    private final JdbcTemplate jdbc = new JdbcTemplate(
        new DriverManagerDataSource("jdbc:postgresql://localhost:" + PORT + "/ares", "ares", "ares"));

    private static ParsedDetection detection(String request, String response) {
        ParsedDetection pd = new ParsedDetection("XSS", "high", null, "http://sample.test", "burp-xss", "{}");
        pd.setRequestContent(request);
        pd.setResponseContent(response);
        return pd;
    }

    @Test
    void samplesAreStoredForNewAndReimportedDetectionsWithoutRepeating() {
        String slug = "sample-it-" + System.nanoTime();
        Long orgId = jdbc.queryForObject("INSERT INTO ares.organization (name, slug) VALUES (?, ?) RETURNING id",
            Long.class, slug, slug);
        Long projectId = jdbc.queryForObject("INSERT INTO ares.project (organization_id, name) VALUES (?, ?) RETURNING id",
            Long.class, orgId, slug);
        try {
            ParseResult parsed = new ParseResult();
            parsed.addAsset(new ParsedAsset("http://sample.test", AssetType.WEB_APPLICATION,
                new java.util.LinkedHashMap<>(Map.of("url", "http://sample.test"))));
            ParsedDetection pd = detection("GET /a HTTP/1.1", "HTTP/1.1 200 OK");
            pd.addHttpExchange("GET /b HTTP/1.1", "HTTP/1.1 302 Found");
            parsed.addDetection(pd);
            ImportResult first = importService.processParseResult(projectId, orgId, "burp", parsed);
            assertTrue(first.isSuccess(), first.getMessage());
            assertEquals(List.of("GET /a HTTP/1.1", "GET /b HTTP/1.1"), requests(projectId));

            importService.processParseResult(projectId, orgId, "burp", parsed);
            assertEquals(List.of("GET /a HTTP/1.1", "GET /b HTTP/1.1"), requests(projectId));
        } finally {
            jdbc.update("DELETE FROM ares.detection WHERE project_id = ?", projectId);
            jdbc.update("DELETE FROM ares.scan_import WHERE project_id = ?", projectId);
            jdbc.update("DELETE FROM ares.project WHERE id = ?", projectId);
            jdbc.update("DELETE FROM ares.organization WHERE id = ?", orgId);
        }
    }

    private List<String> requests(Long projectId) {
        return jdbc.queryForList("SELECT s.request_content FROM ares.detection_http_sample s "
            + "JOIN ares.detection d ON d.id = s.detection_id WHERE d.project_id = ? ORDER BY s.id", String.class, projectId);
    }
}
