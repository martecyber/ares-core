package com.martecyber.ares.plugins;

import com.martecyber.ares.plugins.dto.RepositoryCatalogDto;
import com.martecyber.ares.plugins.dto.RepositoryPluginVersionsDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Works out what has to happen before a plugin can be installed: which dependencies to install,
 * enable or update, in which order. Nothing is changed here — every JAR that would be installed
 * is downloaded and its own {@code plugin.json} read first (it, not the repository index, says
 * what that plugin needs in turn), so a chain that cannot be completed is rejected before the
 * first plugin is touched.
 *
 * <p>Repositories are searched oldest-added first (the official one is seeded first), the same
 * priority {@link PluginBrowseService} uses, so a later repository cannot shadow a dependency.
 */
class PluginDependencyResolver {

    private static final Logger log = LoggerFactory.getLogger(PluginDependencyResolver.class);

    enum Action { INSTALL, ENABLE, UPDATE }

    /** {@code jar}/{@code downloadUrl}/{@code checksum}/{@code repositorySourceId} are null for
     *  {@link Action#ENABLE}; {@code installed} is null for {@link Action#INSTALL}. */
    record Step(Action action, String pluginId, String version, String displayName, Plugin installed,
                PluginManifest manifest, Path jar, String downloadUrl, String checksum, Long repositorySourceId) {}

    /** {@code steps} is ordered: a plugin always comes after everything it depends on. */
    record Plan(List<Step> steps) implements AutoCloseable {
        @Override
        public void close() {
            for (Step s : steps) {
                if (s.jar() == null) continue;
                try { Files.deleteIfExists(s.jar()); }
                catch (IOException e) { log.debug("Could not delete temporary plugin JAR {}", s.jar(), e); }
            }
        }
    }

    /** What the resolver needs from {@link PluginService}: fetching a JAR (verifying its
     *  checksum) and the same checks any directly installed plugin goes through. */
    interface Host {
        Path fetch(String downloadUrl, String expectedChecksumSha256) throws IOException;
        PluginManifest readManifest(Path jar) throws IOException;
        boolean isInstallable(RepositoryPluginVersionsDto.Version version);
        String instanceVersions();
    }

    private final PluginRepository repo;
    private final PluginRepositorySourceRepository repoSourceRepo;
    private final PluginRepositoryClient client;
    private final Host host;

    PluginDependencyResolver(PluginRepository repo, PluginRepositorySourceRepository repoSourceRepo,
                             PluginRepositoryClient client, Host host) {
        this.repo = repo;
        this.repoSourceRepo = repoSourceRepo;
        this.client = client;
        this.host = host;
    }

    /** @throws PluginDependencyException listing every dependency that cannot be satisfied. */
    Plan resolve(PluginManifest root) {
        Resolution r = new Resolution(root.id());
        for (PluginManifest.PluginDependency d : root.dependsOn()) r.require(root.id(), d);
        Plan plan = new Plan(List.copyOf(r.steps.values()));
        if (!r.problems.isEmpty()) {
            plan.close();
            throw PluginDependencyException.unresolved(root.id(), r.firstMissing, r.firstDisabled, r.problems);
        }
        return plan;
    }

    private final class Resolution {
        private final String rootId;
        private final Map<String, Step> steps = new LinkedHashMap<>();
        private final Set<String> visiting = new HashSet<>();
        private final List<String> problems = new ArrayList<>();
        private String firstMissing;
        private boolean firstDisabled;

        private Resolution(String rootId) {
            this.rootId = rootId;
            visiting.add(rootId);
        }

        private void problem(String dependencyId, boolean disabled, String message) {
            if (firstMissing == null) {
                firstMissing = dependencyId;
                firstDisabled = disabled;
            }
            problems.add(message);
        }

        private void require(String requiredBy, PluginManifest.PluginDependency dependency) {
            String id = dependency.pluginId();
            if (visiting.contains(id)) {
                problem(id, false, "Circular dependency between '" + requiredBy + "' and '" + id + "'");
                return;
            }
            Step planned = steps.get(id);
            if (planned != null) {
                if (!inRange(planned.version(), dependency)) {
                    problem(id, false, "'" + requiredBy + "' requires '" + id + "' " + range(dependency)
                        + ", but another plugin in this installation needs version " + planned.version());
                }
                return;
            }

            Plugin installed = repo.findByPluginId(id).orElse(null);
            if (installed != null && inRange(installed.getVersion(), dependency)) {
                if (installed.isEnabled()) return;
                visiting.add(id);
                for (PluginManifest.PluginDependency d : installed.getDependsOn()) require(id, d);
                visiting.remove(id);
                steps.put(id, new Step(Action.ENABLE, id, installed.getVersion(), installed.getDisplayName(),
                    installed, null, null, null, null, null));
                return;
            }
            install(requiredBy, dependency, installed);
        }

        /** Installs {@code dependency}, or updates it when {@code installed} is not null. */
        private void install(String requiredBy, PluginManifest.PluginDependency dependency, Plugin installed) {
            String id = dependency.pluginId();
            String need = "'" + requiredBy + "' requires '" + id + "' " + range(dependency)
                + (installed == null ? "" : " (version " + installed.getVersion() + " is installed)");
            boolean disabled = installed != null && !installed.isEnabled();

            Candidate candidate = find(dependency);
            if (candidate == null) {
                problem(id, disabled, need + ": no enabled repository offers a suitable version for this instance ("
                    + host.instanceVersions() + ")");
                return;
            }
            String version = candidate.entry().version();
            if (installed != null) {
                List<String> blockers = repo.findAll().stream()
                    .filter(p -> !p.getPluginId().equals(rootId))
                    .filter(p -> p.getDependsOn().stream()
                        .anyMatch(d -> d.pluginId().equals(id) && !inRange(version, d)))
                    .map(Plugin::getPluginId)
                    .toList();
                if (!blockers.isEmpty()) {
                    problem(id, disabled, need + ": updating it to " + version + " would break " + String.join(", ", blockers));
                    return;
                }
            }

            Path jar = null;
            PluginManifest manifest;
            try {
                jar = host.fetch(candidate.url(), candidate.entry().checksumSha256());
                manifest = host.readManifest(jar);
                if (!id.equals(manifest.id()) || !version.equals(manifest.version())) {
                    throw new IOException("the downloaded JAR is " + manifest.id() + " " + manifest.version());
                }
            } catch (Exception e) {
                if (jar != null) {
                    try { Files.deleteIfExists(jar); } catch (IOException ignored) { /* temporary file */ }
                }
                problem(id, disabled, need + ": version " + version + " could not be downloaded (" + e.getMessage() + ")");
                return;
            }

            visiting.add(id);
            for (PluginManifest.PluginDependency d : manifest.dependsOn()) require(id, d);
            visiting.remove(id);
            steps.put(id, new Step(installed == null ? Action.INSTALL : Action.UPDATE, id, version,
                manifest.displayName(), installed, manifest, jar, candidate.url(),
                candidate.entry().checksumSha256(), candidate.repositorySourceId()));
        }

        private Candidate find(PluginManifest.PluginDependency dependency) {
            List<PluginRepositorySource> sources = repoSourceRepo.findAllByEnabledTrue().stream()
                .sorted(Comparator.comparing(PluginRepositorySource::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
            for (PluginRepositorySource source : sources) {
                try {
                    RepositoryCatalogDto.Entry listed = client.fetchCatalog(source.getBaseUrl()).plugins().stream()
                        .filter(p -> dependency.pluginId().equals(p.id()))
                        .findFirst().orElse(null);
                    if (listed == null) continue;
                    RepositoryPluginVersionsDto.Version best = client
                        .fetchPluginVersions(source.getBaseUrl(), listed.id(), listed.path())
                        .versions().stream()
                        .filter(v -> !v.yanked() && host.isInstallable(v) && inRange(v.version(), dependency))
                        .max((a, b) -> PluginVersions.compare(a.version(), b.version()))
                        .orElse(null);
                    if (best != null) {
                        return new Candidate(source.getId(), best,
                            client.resolveDownloadUrl(source.getBaseUrl(), best.downloadUrl()));
                    }
                } catch (Exception e) {
                    log.warn("Plugin repository '{}' could not be searched for '{}': {}",
                        source.getName(), dependency.pluginId(), e.getMessage());
                }
            }
            return null;
        }
    }

    private record Candidate(Long repositorySourceId, RepositoryPluginVersionsDto.Version entry, String url) {}

    private static boolean inRange(String version, PluginManifest.PluginDependency d) {
        return PluginVersionRange.isInRange(version, d.minVersion(), d.maxVersion());
    }

    private static String range(PluginManifest.PluginDependency d) {
        if (d.minVersion() != null && d.maxVersion() != null) return d.minVersion() + "–" + d.maxVersion();
        if (d.minVersion() != null) return ">= " + d.minVersion();
        if (d.maxVersion() != null) return "<= " + d.maxVersion();
        return "(any version)";
    }
}
