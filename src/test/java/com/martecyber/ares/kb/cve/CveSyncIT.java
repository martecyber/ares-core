package com.martecyber.ares.kb.cve;

import com.martecyber.ares.jobs.JobService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * End-to-end CVE sync (clone, full scan, delta) against a local synthetic cvelistV5-like repo and
 * a real Postgres — port override via -DAQL_IT_PG_PORT, like the other ITs. It empties
 * {@code ares.cve}, so it only runs when -Dcve.it.n (number of CVEs) is given: point it at a
 * throwaway database. Also prints timings, so it doubles as the sync benchmark.
 */
@SpringBootTest
@ActiveProfiles("dev")
@org.junit.jupiter.api.condition.EnabledIfSystemProperty(named = "cve.it.n", matches = "\\d+")
class CveSyncIT {

    private static final Path ROOT;
    static {
        try { ROOT = Files.createTempDirectory("cve-sync-it"); }
        catch (IOException e) { throw new java.io.UncheckedIOException(e); }
    }

    @org.junit.jupiter.api.AfterAll
    static void deleteRepos() throws IOException {
        org.springframework.util.FileSystemUtils.deleteRecursively(ROOT);
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        String url = "jdbc:postgresql://localhost:" + Integer.getInteger("AQL_IT_PG_PORT", 15432) + "/ares";
        registry.add("spring.datasource.url", () -> url + "?currentSchema=ares");
        registry.add("spring.flyway.url", () -> url);
        registry.add("spring.flyway.user", () -> "ares");
        registry.add("spring.flyway.password", () -> "ares");
        // file:// so that --depth is honoured (git ignores it for plain local paths)
        registry.add("ares.kb.cve.repo-url", () -> ROOT.resolve("origin").toUri().toString());
        registry.add("ares.kb.cve.repo-path", () -> ROOT.resolve("clone").toString());
    }

    @Autowired private CveService service;
    @Autowired private JobService jobService;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void fullResyncAndDelta() throws Exception {
        int n = Integer.getInteger("cve.it.n");
        jdbc.update("delete from ares.cve");
        jdbc.update("delete from ares.cve_sync_state");

        Path origin = Files.createDirectories(ROOT.resolve("origin/cves"));
        for (int i = 0; i < n; i++) write(origin, i, "2024-01-01T00:00:00Z", "original");
        git("init", "-q", "-b", "main");
        commit("first");

        run("initial load", false);
        assertEquals(n, count("select count(*) from ares.cve"));

        assertEquals(n, count("select count(*) from ares.cve where ssvc->>'exploitation' = 'poc'"));
        Process shallow = new ProcessBuilder("git", "-C", ROOT.resolve("clone").toString(),
            "rev-parse", "--is-shallow-repository").start();
        assertEquals("true", new String(shallow.getInputStream().readAllBytes()).trim());

        String before = jdbc.queryForObject("select md5(string_agg(xmin::text, ',' order by id)) from ares.cve", String.class);
        run("full resync, nothing changed", true);
        assertEquals(before, jdbc.queryForObject(
            "select md5(string_agg(xmin::text, ',' order by id)) from ares.cve", String.class),
            "an unchanged resync must not rewrite any row");

        for (int i = 0; i < n / 10; i++) write(origin, i, "2024-02-02T00:00:00Z", "changed");
        for (int i = n; i < n + 100; i++) write(origin, i, "2024-02-02T00:00:00Z", "added");
        commit("second");
        run("delta", false);

        assertEquals(n + 100, count("select count(*) from ares.cve"));
        assertEquals(n / 10, count("select count(*) from ares.cve where description like 'changed%'"));
        assertEquals(100, count("select count(*) from ares.cve where description like 'added%'"));
        assertEquals(n + 100, service.stats().total());

        // A full resync must still pick up content that differs while dateUpdated does not
        // (that is what re-running it after a parser change relies on).
        jdbc.update("update ares.cve set description = 'stale' where cve_id = 'CVE-2024-100000'");
        run("full resync, one stale row", true);
        assertEquals(0, count("select count(*) from ares.cve where description = 'stale'"));

        // One sync at a time: update and full download share the clone, so neither may start
        // while the other runs, and the request must return without waiting for the sync.
        Long first = service.triggerFullSync();
        assertThrows(com.martecyber.ares.common.ConflictException.class, service::triggerSync);
        assertThrows(com.martecyber.ares.common.ConflictException.class, service::triggerFullSync);
        assertEquals("completed", waitFor(first));
        assertEquals("completed", waitFor(service.triggerSync()), "allowed again once it finished");
    }

    private String waitFor(Long jobId) throws InterruptedException {
        String status;
        do {
            Thread.sleep(100);
            status = jdbc.queryForObject("select status from ares.job where id = ?", String.class, jobId);
        } while (!status.equals("completed") && !status.equals("failed"));
        return status;
    }

    private long count(String sql) { return jdbc.queryForObject(sql, Long.class); }

    private void run(String label, boolean full) throws InterruptedException {
        long start = System.nanoTime();
        Long jobId = full ? service.triggerFullSync() : service.triggerSync();
        String status;
        do {
            Thread.sleep(100);
            status = jdbc.queryForObject("select status from ares.job where id = ?", String.class, jobId);
        } while (!status.equals("completed") && !status.equals("failed"));
        assertEquals("completed", status, label);
        System.out.printf("BENCH %s: %.1f s%n", label, (System.nanoTime() - start) / 1e9);
    }

    private static void write(Path dir, int i, String updated, String text) throws IOException {
        String id = "CVE-2024-" + (100000 + i);
        Files.writeString(dir.resolve(id + ".json"), """
            {"cveMetadata":{"cveId":"%s","state":"PUBLISHED","datePublished":"2024-01-01T00:00:00Z","dateUpdated":"%s"},
             "containers":{"cna":{"providerMetadata":{"shortName":"acme"},
               "descriptions":[{"lang":"en","value":"%s %s"}],
               "problemTypes":[{"descriptions":[{"type":"CWE","cweId":"CWE-79"}]}],
               "affected":[{"vendor":"acme","product":"widget","versions":[{"version":"1.0","status":"affected","lessThan":"2.0"}]}],
               "references":[{"url":"https://example.com/%s","name":"advisory","tags":["vendor-advisory"]}],
               "metrics":[{"cvssV3_1":{"baseScore":7.5,"baseSeverity":"HIGH","vectorString":"CVSS:3.1/AV:N"}}]},
               "adp":[{"metrics":[{"other":{"type":"ssvc","content":{"role":"CISA Coordinator","version":"2.0.3",
                 "timestamp":"2024-01-01T10:00:00.1234567Z","options":[{"Exploitation":"poc"}]}}}]}]}}
            """.formatted(id, updated, text, "lorem ipsum ".repeat(30), id));
    }

    private static void commit(String message) throws Exception {
        git("add", "-A");
        git("-c", "user.name=it", "-c", "user.email=it@example.com", "commit", "-q", "-m", message);
    }

    private static void git(String... args) throws Exception {
        List<String> cmd = new ArrayList<>(List.of("git", "-C", ROOT.resolve("origin").toString()));
        cmd.addAll(List.of(args));
        assertEquals(0, new ProcessBuilder(cmd).inheritIO().start().waitFor());
    }
}
