package com.martecyber.ares.assets;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Keeps {@link AssetTypeRegistry} and the {@code plugin_asset_catalog} table in step, so a plugin's
 * types are still known after a restart with that plugin disabled or gone.
 */
@Service
public class PluginAssetCatalogService {

    private static final Logger log = LoggerFactory.getLogger(PluginAssetCatalogService.class);
    private static final ObjectMapper JSON = new ObjectMapper();

    private final JdbcTemplate jdbc;

    public PluginAssetCatalogService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Everything starts inactive; loading a plugin activates its own entry. */
    @PostConstruct
    void restore() {
        jdbc.query("SELECT plugin_id, catalog::text FROM ares.plugin_asset_catalog ORDER BY plugin_id", rs -> {
            String pluginId = rs.getString(1);
            try {
                AssetTypeRegistry.put(pluginId, JSON.readValue(rs.getString(2), AssetTypeRegistry.Catalog.class), false);
            } catch (Exception e) {
                log.error("Could not restore the asset types of plugin '{}'", pluginId, e);
            }
        });
    }

    public void register(String pluginId, List<AssetTypeSpec> types, List<AssetLinkSpec> links) {
        AssetTypeRegistry.Catalog catalog = AssetTypeRegistry.prepare(pluginId, types, links);
        try {
            jdbc.update("INSERT INTO ares.plugin_asset_catalog (plugin_id, catalog) VALUES (?, ?::jsonb) "
                + "ON CONFLICT (plugin_id) DO UPDATE SET catalog = EXCLUDED.catalog", pluginId,
                JSON.writeValueAsString(catalog));
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalStateException("Could not store the asset types of plugin '" + pluginId + "'", e);
        }
        AssetTypeRegistry.put(pluginId, catalog, true);
    }

    public void deactivate(String pluginId) {
        AssetTypeRegistry.deactivate(pluginId);
    }
}
