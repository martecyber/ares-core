package com.martecyber.ares.setup;

import com.martecyber.ares.users.UserRoleRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.hibernate.Session;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.nio.charset.StandardCharsets;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase.Replace;

/**
 * The database side of first-run setup, against a fully-migrated Postgres (same out-of-band
 * container convention as the sibling ITs): the "does an admin exist?" query that decides whether
 * the wizard shows, and the V220 migration that removes the seeded default administrator. Every
 * test rolls back, so the shared database is left untouched.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = Replace.NONE)
class SetupDatabaseIT {

    private static final String SEEDED_HASH = "$2b$10$kG6oDoO6fzSelW.XGgDCEOev0YEffZoDPAOClO0LD6zeCpaWROdAa";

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

    @Autowired private UserRoleRepository userRoles;
    @PersistenceContext private EntityManager em;

    private long adminRoleId;

    @BeforeEach
    void lookupRole() {
        adminRoleId = ((Number) em.createNativeQuery("SELECT id FROM ares.role WHERE code = 'MSSP_ADMIN'")
            .getSingleResult()).longValue();
    }

    private long insertUser(String email, String status, String hash) {
        return ((Number) em.createNativeQuery(
            "INSERT INTO ares.\"user\"(email, display_name, password_hash, status, mfa_enforced) "
                + "VALUES (?1, 'T', convert_to(?2, 'UTF8'), ?3, FALSE) RETURNING id")
            .setParameter(1, email).setParameter(2, hash).setParameter(3, status).getSingleResult()).longValue();
    }

    private void grantAdmin(long userId) {
        em.createNativeQuery("INSERT INTO ares.user_role(user_id, role_id, organization_id) VALUES (?1, ?2, 0)")
            .setParameter(1, userId).setParameter(2, adminRoleId).executeUpdate();
    }

    private long count(String sql) {
        return ((Number) em.createNativeQuery(sql).getSingleResult()).longValue();
    }

    private void runMigration() throws Exception {
        String sql = new String(new ClassPathResource("db/migration/V220__remove_seeded_admin.sql")
            .getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        em.unwrap(Session.class).doWork(c -> {
            try (Statement st = c.createStatement()) { st.execute(sql); }
        });
    }

    /** Empties users and organizations (inside the test's rolled-back transaction). */
    private void emptyInstance() {
        em.createNativeQuery("DELETE FROM ares.organization").executeUpdate();
        em.createNativeQuery("DELETE FROM ares.\"user\"").executeUpdate();
    }

    @Test
    void countsOnlyActiveHoldersOfTheAdminRole() {
        long before = userRoles.countActiveByRoleCode("MSSP_ADMIN");

        long active = insertUser("setup-it-active@example.test", "active", "x");
        grantAdmin(active);
        long deleted = insertUser("setup-it-deleted@example.test", "deleted", "x");
        grantAdmin(deleted);
        insertUser("setup-it-plain@example.test", "active", "x"); // no role at all
        em.flush();

        assertEquals(before + 1, userRoles.countActiveByRoleCode("MSSP_ADMIN"));
        assertEquals(0, userRoles.countActiveByRoleCode("NO_SUCH_ROLE"));
    }

    @Test
    void migrationRemovesTheSeededAdminOnAPristineDatabase() throws Exception {
        emptyInstance();
        grantAdmin(insertUser("admin@example.com", "active", SEEDED_HASH));
        em.flush();

        runMigration();

        assertEquals(0, count("SELECT count(*) FROM ares.\"user\""));
        assertEquals(0, count("SELECT count(*) FROM ares.user_role WHERE organization_id = 0"));
    }

    @Test
    void migrationKeepsTheSeededAdminOnceAnotherUserExists() throws Exception {
        emptyInstance();
        insertUser("admin@example.com", "active", SEEDED_HASH);
        insertUser("someone@example.test", "active", "x");
        em.flush();

        runMigration();

        assertEquals(2, count("SELECT count(*) FROM ares.\"user\""));
    }

    @Test
    void migrationKeepsAnAdminWhosePasswordWasChanged() throws Exception {
        emptyInstance();
        insertUser("admin@example.com", "active", "$2b$12$changed.by.the.owner.................................");
        em.flush();

        runMigration();

        assertEquals(1, count("SELECT count(*) FROM ares.\"user\""));
    }

    @Test
    void migrationKeepsTheSeededAdminOnceAnOrganizationExists() throws Exception {
        emptyInstance();
        insertUser("admin@example.com", "active", SEEDED_HASH);
        em.createNativeQuery("INSERT INTO ares.organization(name, slug) VALUES ('Acme', 'setup-it-acme')").executeUpdate();
        em.flush();

        runMigration();

        assertEquals(1, count("SELECT count(*) FROM ares.\"user\""));
    }
}
