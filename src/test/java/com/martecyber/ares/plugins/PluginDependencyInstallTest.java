package com.martecyber.ares.plugins;

import com.martecyber.ares.plugins.dto.PluginDto;
import com.martecyber.ares.plugins.dto.RepositoryCatalogDto;
import com.martecyber.ares.plugins.dto.RepositoryPluginVersionsDto;
import com.martecyber.ares.storage.StorageService;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.io.File;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Installing a chain of dependent plugins from a repository. The repository serves "JARs" whose
 *  content is just {@code id:version}, which the mocked loader turns back into a manifest. */
class PluginDependencyInstallTest {

    private final Map<String, Plugin> installed = new LinkedHashMap<>();
    private final Map<String, PluginManifest> manifests = new LinkedHashMap<>();
    private final Map<String, List<String>> published = new LinkedHashMap<>();
    private final List<String> loadedInOrder = new ArrayList<>();
    private PluginLoader loader;
    private PluginService service;
    private HttpServer server;

    @TempDir
    Path pluginsDir;

    @BeforeEach
    void setUp() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            byte[] body = exchange.getRequestURI().getPath().substring(1).getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();

        PluginRepository repo = mock(PluginRepository.class);
        when(repo.findByPluginId(anyString())).thenAnswer(i -> Optional.ofNullable(installed.get(i.<String>getArgument(0))));
        when(repo.findAll()).thenAnswer(i -> new ArrayList<>(installed.values()));
        when(repo.save(any())).thenAnswer(i -> {
            Plugin p = i.getArgument(0);
            installed.put(p.getPluginId(), p);
            return p;
        });
        doAnswer(i -> installed.remove(i.<Plugin>getArgument(0).getPluginId())).when(repo).delete(any());

        loader = mock(PluginLoader.class);
        when(loader.readManifest(any(File.class))).thenAnswer(i ->
            manifests.get(Files.readString(i.<File>getArgument(0).toPath())));
        doAnswer(i -> loadedInOrder.add(i.<PluginManifest>getArgument(0).id())).when(loader).install(any(), any());

        PluginRepositorySource source = new PluginRepositorySource();
        source.setName("test");
        source.setBaseUrl("http://127.0.0.1:" + server.getAddress().getPort() + "/");
        var sources = mock(PluginRepositorySourceRepository.class);
        when(sources.findAllByEnabledTrue()).thenReturn(List.of(source));

        var client = mock(PluginRepositoryClient.class);
        when(client.fetchCatalog(anyString())).thenAnswer(i -> new RepositoryCatalogDto("test", null,
            published.keySet().stream()
                .map(id -> new RepositoryCatalogDto.Entry(id, id, null, null, null, null, null)).toList()));
        when(client.fetchPluginVersions(anyString(), anyString(), isNull())).thenAnswer(i -> {
            String id = i.getArgument(1);
            return new RepositoryPluginVersionsDto(id, id, null, null, null, null, published.get(id).stream()
                .map(v -> new RepositoryPluginVersionsDto.Version(v, "1", null, null, null, null, List.of(),
                    source.getBaseUrl() + id + ":" + v, null, null, null, false))
                .toList());
        });
        when(client.resolveDownloadUrl(anyString(), anyString())).thenAnswer(i -> i.getArgument(1));

        service = new PluginService(repo, loader, sources, client, mock(StorageService.class),
            new InstanceVersions(() -> "1.0.0-beta4", () -> "1.0.0-beta3"), pluginsDir.toString());
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    /** Declares a plugin version; each dependency is {@code id} or {@code id>=version}. */
    private void declare(String id, String version, String... dependencies) {
        var deps = Arrays.stream(dependencies).map(d -> {
            String[] parts = d.split(">=");
            return new PluginManifest.PluginDependency(parts[0], parts.length > 1 ? parts[1] : null, null);
        }).toList();
        manifests.put(id + ":" + version, new PluginManifest(id, version, id, null, null, null, "1", null, null,
            deps, List.of(), List.of(), null, null, null, null));
    }

    private void publish(String id, String version, String... dependencies) {
        declare(id, version, dependencies);
        published.computeIfAbsent(id, k -> new ArrayList<>()).add(version);
    }

    private void preinstall(String id, String version, boolean enabled, String... dependencies) {
        declare(id, version, dependencies);
        Plugin p = new Plugin();
        p.setPluginId(id);
        p.setDisplayName(id);
        p.setVersion(version);
        p.setFilename(id + "-" + version + ".jar");
        p.setEnabled(enabled);
        p.setDependsOn(manifests.get(id + ":" + version).dependsOn());
        installed.put(id, p);
    }

    private InstallResult upload(String id, String version, boolean updateDependencies) {
        return service.installFromUpload(new MockMultipartFile("file", "p.jar", "application/java-archive",
            (id + ":" + version).getBytes(StandardCharsets.UTF_8)), 1L, false, updateDependencies);
    }

    private static List<String> actions(InstallResult result) {
        return assertInstanceOf(InstallResult.Installed.class, result).plugin().dependencies().stream()
            .map(d -> d.action() + " " + d.pluginId() + " " + d.version()).toList();
    }

    @Test
    void installsTheWholeChainDependenciesFirst() {
        publish("base", "1.0.0-beta9");
        publish("base", "1.0.0-beta10");
        publish("azure", "1.0.0", "base");
        declare("apim", "1.0.0", "azure");

        assertEquals(List.of("installed base 1.0.0-beta10", "installed azure 1.0.0"),
            actions(upload("apim", "1.0.0", false)));
        assertEquals(List.of("base", "azure", "apim"), loadedInOrder);
    }

    @Test
    void installsNothingWhenAnyLinkOfTheChainIsUnavailable() {
        publish("azure", "1.0.0", "base>=2.0.0");
        publish("base", "1.0.0");
        declare("apim", "1.0.0", "azure", "ghost");

        var ex = assertThrows(PluginDependencyException.class, () -> upload("apim", "1.0.0", false));

        assertTrue(ex.getMessage().contains("'azure' requires 'base' >= 2.0.0"), ex.getMessage());
        assertTrue(ex.getMessage().contains("'apim' requires 'ghost'"), ex.getMessage());
        assertTrue(installed.isEmpty());
        verify(loader, never()).install(any(), any());
    }

    @Test
    void rejectsACircularDependency() {
        publish("a", "1.0.0", "b");
        publish("b", "1.0.0", "a");
        declare("root", "1.0.0", "a");

        var ex = assertThrows(PluginDependencyException.class, () -> upload("root", "1.0.0", false));
        assertTrue(ex.getMessage().contains("Circular"), ex.getMessage());
        assertTrue(installed.isEmpty());
    }

    @Test
    void enablesADisabledDependency() {
        preinstall("base", "1.0.0", false);
        declare("azure", "1.0.0", "base");
        cacheJar("base", "1.0.0");

        assertEquals(List.of("enabled base 1.0.0"), actions(upload("azure", "1.0.0", false)));
        assertTrue(installed.get("base").isEnabled());
    }

    @Test
    void asksBeforeUpdatingAnInstalledDependencyAndThenReloadsItsOtherDependents() {
        preinstall("base", "1.0.0", true);
        preinstall("sibling", "1.0.0", true, "base");
        cacheJar("sibling", "1.0.0");
        publish("base", "2.0.0");
        declare("azure", "1.0.0", "base>=2.0.0");

        var asked = assertInstanceOf(InstallResult.DependencyUpdates.class, upload("azure", "1.0.0", false));
        assertEquals("2.0.0", asked.dependencyUpdates().get(0).newVersion());
        assertEquals("1.0.0", installed.get("base").getVersion());
        assertFalse(installed.containsKey("azure"));

        assertEquals(List.of("updated base 2.0.0"), actions(upload("azure", "1.0.0", true)));
        verify(loader, atLeastOnce()).invalidate("sibling");
        verify(loader, atLeastOnce()).load(argThat(m -> m.id().equals("sibling")), any());
    }

    @Test
    void removesWhatItInstalledWhenTheRequestedPluginFailsToLoad() {
        publish("base", "1.0.0");
        declare("azure", "1.0.0", "base");
        doThrow(new IllegalStateException("boom")).when(loader)
            .install(argThat(m -> m != null && m.id().equals("azure")), any());

        assertThrows(Exception.class, () -> upload("azure", "1.0.0", false));
        assertTrue(installed.isEmpty());
        verify(loader).forget("base");
    }

    @Test
    void readsPrereleaseNumbersAsNumbers() {
        assertTrue(PluginVersions.compare("1.0.0-beta10", "1.0.0-beta9") > 0);
        assertTrue(PluginVersions.compare("1.0.0-beta1", "1.0.0") < 0);
        assertTrue(PluginVersions.compare("1.0.0-alpha2", "1.0.0-beta1") < 0);
    }

    /** Puts an already installed plugin's JAR in the local cache so it can be loaded. */
    private void cacheJar(String id, String version) {
        try {
            Files.writeString(pluginsDir.resolve(id + "-" + version + ".jar"), id + ":" + version);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
