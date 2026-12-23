package com.martecyber.ares.assets;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** The stored catalog survives a restart, over a connection with no {@code currentSchema}. */
class PluginAssetCatalogServiceIT {

    private final JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource(
        "jdbc:postgresql://localhost:" + Integer.getInteger("AQL_IT_PG_PORT", 15432) + "/ares", "ares", "ares"));

    @AfterEach
    void clean() {
        AssetTypeRegistry.clear();
        jdbc.update("DELETE FROM ares.plugin_asset_catalog WHERE plugin_id = 'it-catalog'");
    }

    @Test
    void restoresWhatWasRegisteredAsInactive() {
        org.flywaydb.core.Flyway.configure().dataSource(jdbc.getDataSource()).schemas("ares")
            .locations("classpath:db/migration").load().migrate();
        var service = new PluginAssetCatalogService(jdbc);
        var type = new AssetTypeSpec("it_thing", "ITTHING", "Thing", "pi-box", "#000000", true, "name",
            List.of(new AssetFieldSpec("region", "Region")));
        var link = new AssetLinkSpec("it_thing_ip", "Has IP", Set.of("it_thing"), Set.of("ip"),
            AssetLinkSpec.ScopePropagation.FORWARD);

        service.register("it-catalog", List.of(type), List.of(link));
        service.register("it-catalog", List.of(type), List.of(link));
        AssetTypeRegistry.clear();
        service.restore();

        assertEquals("ITTHING", AssetTypeRegistry.typeCode("it_thing"));
        assertFalse(AssetTypeRegistry.pluginType("it_thing").active());
        assertTrue(AssetTypeRegistry.propagatingLinks(true).contains("it_thing_ip"));
    }
}
