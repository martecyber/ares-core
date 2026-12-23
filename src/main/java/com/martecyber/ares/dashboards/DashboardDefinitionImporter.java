package com.martecyber.ares.dashboards;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.martecyber.ares.plugins.PluginLoadedEvent;
import com.martecyber.ares.projects.ProjectType;
import com.martecyber.ares.projects.ProjectTypeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.jar.JarFile;

/**
 * Turns the dashboard definitions shipped as {@code dashboards/*.json} (the core's own, and each plugin's) into
 * dashboard templates. A definition is imported once: templates belong to the administrator afterwards, so an
 * edited or deleted one is never brought back. A higher {@code version} replaces the widgets of a template
 * nobody has changed.
 */
@Component
public class DashboardDefinitionImporter {

    private static final Logger log = LoggerFactory.getLogger(DashboardDefinitionImporter.class);

    public record Definition(String key, int version, DashboardLevel level, String name, String description,
                             List<Assignment> defaultFor, List<Widget> widgets) {}
    public record Assignment(String projectType, boolean primary) {}
    public record Widget(DashboardWidgetType type, int x, int y, int w, int h, String title, JsonNode config) {}

    private final DashboardRepository dashboards;
    private final DashboardWidgetRepository widgets;
    private final DashboardTemplateDefaultRepository defaults;
    private final ProjectTypeRepository projectTypes;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final ObjectMapper mapper = new ObjectMapper().enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS);

    public DashboardDefinitionImporter(DashboardRepository dashboards, DashboardWidgetRepository widgets,
                                       DashboardTemplateDefaultRepository defaults, ProjectTypeRepository projectTypes,
                                       JdbcTemplate jdbc, PlatformTransactionManager txManager) {
        this.dashboards = dashboards;
        this.widgets = widgets;
        this.defaults = defaults;
        this.projectTypes = projectTypes;
        this.jdbc = jdbc;
        this.tx = new TransactionTemplate(txManager);
    }

    @EventListener(ApplicationReadyEvent.class)
    public void importBuiltIn() throws IOException {
        for (var resource : new PathMatchingResourcePatternResolver().getResources("classpath:dashboards/*.json")) {
            try (InputStream in = resource.getInputStream()) {
                importDefinition("core", mapper.readValue(in, Definition.class));
            }
        }
    }

    /** A broken definition is logged and skipped: it must not stop the plugin that carries it from working. */
    @EventListener
    public void importFromPlugin(PluginLoadedEvent event) {
        try (JarFile jar = new JarFile(event.jar())) {
            var entries = jar.stream()
                .filter(e -> e.getName().startsWith("dashboards/") && e.getName().endsWith(".json"))
                .sorted(Comparator.comparing(java.util.jar.JarEntry::getName)).toList();
            for (var entry : entries) {
                try (InputStream in = jar.getInputStream(entry)) {
                    importDefinition(event.pluginId(), mapper.readValue(in, Definition.class));
                } catch (Exception e) {
                    log.warn("Plugin '{}': could not import dashboard {}: {}", event.pluginId(), entry.getName(), e.getMessage());
                }
            }
        } catch (IOException e) {
            log.warn("Plugin '{}': could not read its dashboards: {}", event.pluginId(), e.getMessage());
        }
    }

    public void importDefinition(String source, Definition def) {
        validate(def);
        tx.executeWithoutResult(status -> apply(source + ":" + def.key(), def));
    }

    private static void validate(Definition def) {
        if (def.key() == null || def.level() == null || def.name() == null || def.widgets() == null) {
            throw new IllegalArgumentException("key, level, name and widgets are required");
        }
        for (Widget w : def.widgets()) {
            if (w.type() == null || !w.type().allowedAt(def.level())) {
                throw new IllegalArgumentException("Widget " + w.type() + " is not available at " + def.level());
            }
        }
    }

    private void apply(String sourceKey, Definition def) {
        var seen = jdbc.queryForList(
            "SELECT version, template_id, fingerprint FROM ares.dashboard_template_import WHERE source_key = ?", sourceKey);
        if (seen.isEmpty()) {
            create(sourceKey, def);
            return;
        }
        var row = seen.get(0);
        Long templateId = (Long) row.get("template_id");
        if (def.version() <= (Integer) row.get("version") || templateId == null) return;
        boolean untouched = fingerprint(widgets.findByDashboardId(templateId)).equals(row.get("fingerprint"));
        if (untouched) {
            widgets.deleteByDashboardId(templateId);
            saveWidgets(templateId, def);
        }
        jdbc.update("UPDATE ares.dashboard_template_import SET version = ?, fingerprint = ? WHERE source_key = ?",
            def.version(), untouched ? fingerprint(widgets.findByDashboardId(templateId)) : row.get("fingerprint"), sourceKey);
    }

    private void create(String sourceKey, Definition def) {
        Dashboard d = new Dashboard();
        d.setLevel(def.level());
        d.setTemplate(true);
        boolean taken = dashboards.findByLevelAndIsTemplateTrueAndNameIgnoreCase(def.level(), def.name()).isPresent();
        d.setName(taken ? def.name() + " (built-in)" : def.name());
        d.setDescription(def.description());
        d = dashboards.save(d);
        saveWidgets(d.getId(), def);
        for (Assignment a : def.defaultFor() == null ? List.<Assignment>of() : def.defaultFor()) {
            Long typeId = null;
            if (a.projectType() != null) {
                typeId = projectTypes.findByCode(a.projectType()).map(ProjectType::getId).orElse(null);
                if (typeId == null) {
                    log.warn("Dashboard {}: no project type {}, default not assigned", sourceKey, a.projectType());
                    continue;
                }
            }
            // an administrator's own choice of what opens first is kept
            boolean primary = a.primary() && !hasPrimary(def.level(), typeId);
            defaults.save(new DashboardTemplateDefault(d.getId(), typeId, primary));
        }
        jdbc.update("INSERT INTO ares.dashboard_template_import (source_key, version, template_id, fingerprint) VALUES (?, ?, ?, ?)",
            sourceKey, def.version(), d.getId(), fingerprint(widgets.findByDashboardId(d.getId())));
    }

    private boolean hasPrimary(DashboardLevel level, Long typeId) {
        return defaults.findByLevel(level).stream()
            .anyMatch(a -> a.isPrimary() && java.util.Objects.equals(a.getProjectTypeId(), typeId));
    }

    private void saveWidgets(Long templateId, Definition def) {
        for (Widget source : def.widgets()) {
            DashboardWidget w = new DashboardWidget();
            w.setDashboardId(templateId);
            w.setType(source.type());
            w.setTitle(source.title());
            w.setConfig(source.config() == null ? "{}" : source.config().toString());
            w.setPosX(source.x());
            w.setPosY(source.y());
            w.setWidth(source.w());
            w.setHeight(source.h());
            widgets.save(w);
        }
    }

    private String fingerprint(List<DashboardWidget> list) {
        List<String> lines = new ArrayList<>();
        for (DashboardWidget w : list) {
            try {
                Object config = mapper.readValue(w.getConfig(), Object.class); // key order independent
                lines.add(mapper.writeValueAsString(java.util.Arrays.asList(
                    w.getTypeName(), w.getTitle(), w.getPosX(), w.getPosY(), w.getWidth(), w.getHeight(), config)));
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }
        lines.sort(Comparator.naturalOrder());
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(String.join("\n", lines).getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
