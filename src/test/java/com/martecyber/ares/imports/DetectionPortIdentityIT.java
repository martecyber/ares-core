package com.martecyber.ares.imports;

import com.martecyber.ares.assets.AssetLinkType;
import com.martecyber.ares.assets.AssetType;
import com.martecyber.ares.detections.Detection;
import com.martecyber.ares.detections.DetectionAffectedAssetRepository;
import com.martecyber.ares.detections.DetectionRepository;
import com.martecyber.ares.detections.DetectionService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Upgrading an instance that already holds host-level detections to findings split by port, on
 * real Postgres. Creates its own organization and project, rolled back with each test.
 */
@SpringBootTest
@ActiveProfiles("dev")
@Transactional
class DetectionPortIdentityIT {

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

    private long orgId;
    private long projectId;
    private static final String SOURCE = "port-it";

    @Autowired private ImportService importService;
    @Autowired private ScanImportRollbackService rollbackService;
    @Autowired private ScanImportRepository scanImportRepo;
    @Autowired private DetectionService detectionService;
    @Autowired private DetectionRepository detectionRepo;
    @Autowired private DetectionAffectedAssetRepository affectedRepo;
    @PersistenceContext private EntityManager em;

    private final String hostExternalId = "uuid-" + System.nanoTime();

    @BeforeEach
    void authenticate() {
        var auth = new TestingAuthenticationToken("1", null, List.of(new SimpleGrantedAuthority("ROLE_MSSP_ADMIN")));
        auth.setAuthenticated(true);
        SecurityContextHolder.getContext().setAuthentication(auth);

        // Committed outside the test transaction: the scan-import record is saved in its own one.
        var jdbc = outsideTheTransaction();
        String slug = "port-it-" + System.nanoTime();
        orgId = jdbc.queryForObject("INSERT INTO ares.organization (name, slug) VALUES (?, ?) RETURNING id",
            Long.class, slug, slug);
        projectId = jdbc.queryForObject("INSERT INTO ares.project (organization_id, name) VALUES (?, ?) RETURNING id",
            Long.class, orgId, slug);
    }

    private static org.springframework.jdbc.core.JdbcTemplate outsideTheTransaction() {
        return new org.springframework.jdbc.core.JdbcTemplate(
            new org.springframework.jdbc.datasource.DriverManagerDataSource(
                "jdbc:postgresql://localhost:" + Integer.getInteger("AQL_IT_PG_PORT", 15432) + "/ares", "ares", "ares"));
    }

    @org.springframework.test.context.transaction.AfterTransaction
    void removeProject() {
        var jdbc = outsideTheTransaction();
        jdbc.update("DELETE FROM ares.scan_import WHERE project_id = ?", projectId);
        jdbc.update("DELETE FROM ares.project WHERE id = ?", projectId);
        jdbc.update("DELETE FROM ares.organization WHERE id = ?", orgId);
    }

    private record Finding(Integer port, String state, String lastSeen) {
        Finding(Integer port, String state) { this(port, state, null); }
    }

    /** What a scanner plugin emits; {@code split=false} is the host-level shape of older versions. */
    private ImportResult sync(String ip, boolean split, Finding... findings) {
        ParseResult parsed = new ParseResult();
        String hostId = "host-" + ip;
        parsed.addAsset(new ParsedAsset(hostId, AssetType.HOST, new java.util.LinkedHashMap<>(Map.of(
            AssetMetadataKeys.EXTERNAL_ID_TOOL_KEY, SOURCE,
            AssetMetadataKeys.EXTERNAL_ID_VALUE_KEY, hostExternalId))));
        parsed.addAsset(new ParsedAsset("iface-" + ip, AssetType.INTERFACE,
            new java.util.LinkedHashMap<>(Map.of("ip", ip, "host", hostId))));
        parsed.addAsset(new ParsedAsset(ip, AssetType.IP));
        parsed.addLink(hostId, "iface-" + ip, AssetLinkType.HOST_INTERFACE);
        parsed.addLink("iface-" + ip, ip, AssetLinkType.INTERFACE_IP);
        for (Finding f : findings) {
            ParsedDetection pd = new ParsedDetection("Self-signed certificate", "medium", null, hostId, "57582",
                "{}", f.state());
            if (f.port() != null) {
                String serviceId = ip + ":" + f.port() + "/tcp";
                parsed.addAsset(new ParsedAsset(serviceId, AssetType.SERVICE,
                    new java.util.LinkedHashMap<>(Map.of("port", f.port(), "protocol", "tcp"))));
                parsed.addLink("iface-" + ip, serviceId, AssetLinkType.INTERFACE_SERVICE);
                if (split) pd.detectedOnService(serviceId, f.port(), "tcp");
            }
            if (f.lastSeen() != null) pd.setLastSeen(java.time.OffsetDateTime.parse(f.lastSeen()));
            parsed.addDetection(pd);
        }
        ImportResult result = importService.processParseResult(projectId, orgId, SOURCE, parsed);
        assertTrue(result.isSuccess(), result.getMessage());
        em.flush();
        return result;
    }

    private List<Detection> detections() {
        return em.createQuery("select d from Detection d where d.projectId = :p and d.sourceType = :s", Detection.class)
            .setParameter("p", projectId).setParameter("s", SOURCE).getResultList().stream()
            .sorted(Comparator.comparing(Detection::getId)).toList();
    }

    private String assetIdentifier(Long assetId) {
        return em.find(com.martecyber.ares.assets.Asset.class, assetId).getIdentifier();
    }

    @Test
    void theExistingDetectionMovesToOnePortAndOnlyTheOthersAreAdded() {
        sync("10.99.0.1", false, new Finding(443, "open"), new Finding(8443, "open"));
        Detection original = detections().get(0);
        assertEquals(1, detections().size());
        Long hostAssetId = original.getAssetId();
        detectionService.updateStatus(original.getId(), "affected", "triaged");

        // Fixed port listed first: the still-open one must be the one that takes over.
        ImportResult upgraded = sync("10.99.0.1", true, new Finding(8443, "fixed"), new Finding(443, "open"));

        assertEquals(1, upgraded.getDetectionsCreated());
        assertEquals(2, detections().size());
        Detection kept = detections().get(0);
        Detection added = detections().get(1);
        assertEquals(original.getId(), kept.getId());
        assertEquals("affected", kept.getStatus());
        assertEquals("10.99.0.1:443/tcp", assetIdentifier(kept.getAssetId()));
        assertEquals("fixed", added.getStatus());
        for (Detection d : detections()) {
            assertEquals(List.of(hostAssetId),
                affectedRepo.findByDetectionId(d.getId()).stream().map(a -> a.getAssetId()).toList());
        }
        // The host's own page still lists them.
        assertEquals(2, detectionService.list(projectId, List.of(hostAssetId), null, null, null, null,
            "createdAt", "desc", 0, 50).getTotalElements());

        ImportResult again = sync("10.99.0.1", true, new Finding(443, "open"), new Finding(8443, "fixed"));
        assertEquals(0, again.getDetectionsCreated());

        ImportResult newAddress = sync("10.99.0.2", true, new Finding(443, "open"), new Finding(8443, "fixed"));
        assertEquals(0, newAddress.getDetectionsCreated());
        assertEquals("10.99.0.2:443/tcp", assetIdentifier(detections().get(0).getAssetId()));
    }

    @Test
    void aDetectionAlreadyInAFindingMovesItsAffectionLinksToTheService() {
        sync("10.99.3.1", false, new Finding(443, "open"));
        Long id = detections().get(0).getId();
        Long hostAssetId = detections().get(0).getAssetId();
        detectionService.escalate(id, new com.martecyber.ares.detections.dto.EscalateDetectionRequest(
            "new_finding", null, "Finding", null, projectId, null));
        Long affectionId = ((Number) em.createNativeQuery(
            "select affection_id from ares.affection_detection where detection_id = :d")
            .setParameter("d", id).getSingleResult()).longValue();
        // The finding says this detection (at the host) affects the host itself.
        em.createNativeQuery("insert into ares.affection_affects_link (affection_id, detected_asset_id, affects_asset_id)"
            + " values (:a, :h, :h)").setParameter("a", affectionId).setParameter("h", hostAssetId).executeUpdate();

        ImportResult upgraded = sync("10.99.3.1", true, new Finding(443, "open"));

        assertEquals(0, upgraded.getDetectionsCreated());
        Long serviceId = detections().get(0).getAssetId();
        assertEquals("10.99.3.1:443/tcp", assetIdentifier(serviceId));
        em.clear();
        assertEquals(List.of(serviceId), em.createNativeQuery(
            "select asset_id from ares.affection_asset where affection_id = :a and role = 'detected_at'")
            .setParameter("a", affectionId).getResultList().stream().map(o -> ((Number) o).longValue()).toList());
        assertEquals(List.of(List.of(serviceId, hostAssetId)), em.createNativeQuery(
            "select detected_asset_id, affects_asset_id from ares.affection_affects_link where affection_id = :a")
            .setParameter("a", affectionId).getResultList().stream()
            .map(o -> { Object[] r = (Object[]) o; return List.of(((Number) r[0]).longValue(), ((Number) r[1]).longValue()); }).toList());
    }

    @Test
    void lastDetectionIsTheDateTheSourceReports() {
        // Imported before any date was reported: import time.
        sync("10.99.4.1", true, new Finding(443, "open"));
        var importTime = detections().get(0).getLastSeen();

        sync("10.99.4.1", true, new Finding(443, "open", "2026-01-10T08:00:00Z"));
        var reported = java.time.OffsetDateTime.parse("2026-01-10T08:00:00Z");
        assertTrue(importTime.isAfter(reported));
        assertTrue(detections().get(0).getLastSeen().isEqual(reported));

        // An older report, a fixed record without date and an undated one leave it alone.
        sync("10.99.4.1", true, new Finding(443, "open", "2025-12-01T08:00:00Z"));
        sync("10.99.4.1", true, new Finding(443, "fixed"));
        sync("10.99.4.1", true, new Finding(443, "open"));
        assertTrue(detections().get(0).getLastSeen().isEqual(reported));

        sync("10.99.4.1", true, new Finding(443, "open", "2026-02-10T08:00:00Z"));
        assertTrue(detections().get(0).getLastSeen().isEqual(java.time.OffsetDateTime.parse("2026-02-10T08:00:00Z")));
    }

    @Test
    void rollingBackTheUpgradeImportPutsTheDetectionBack() {
        sync("10.99.1.1", false, new Finding(443, "open"));
        Long original = detections().get(0).getId();
        Long hostAssetId = detections().get(0).getAssetId();
        sync("10.99.1.1", true, new Finding(443, "open"), new Finding(8443, "open"));
        Long upgradeImport = scanImportRepo.findByProjectIdOrderByCreatedAtDesc(projectId,
            org.springframework.data.domain.PageRequest.of(0, 1)).getContent().get(0).getId();

        var result = rollbackService.rollback(projectId, upgradeImport);
        em.flush();

        assertEquals(1, result.detectionsDeleted(), result.blocked().toString());
        assertEquals(List.of(original), detections().stream().map(Detection::getId).toList());
        assertEquals(hostAssetId, detections().get(0).getAssetId());
    }

    @Test
    void acceptanceInTheSourceIsFollowedButNeverOverridesTheAnalyst() {
        sync("10.99.2.1", true, new Finding(443, "open"));
        sync("10.99.2.1", true, new Finding(443, "accepted"));
        assertEquals("ignored", detections().get(0).getStatus());

        sync("10.99.2.1", true, new Finding(443, "open"));
        assertEquals("reopened", detections().get(0).getStatus());

        sync("10.99.2.1", true, new Finding(443, "accepted"));
        detectionService.updateStatus(detections().get(0).getId(), "reopened", null);
        sync("10.99.2.1", true, new Finding(443, "accepted"));
        assertEquals("reopened", detections().get(0).getStatus());

        detectionService.updateStatus(detections().get(0).getId(), "ignored", null);
        sync("10.99.2.1", true, new Finding(443, "open"));
        assertEquals("ignored", detections().get(0).getStatus());
    }
}
