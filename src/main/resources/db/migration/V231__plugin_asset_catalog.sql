-- Asset types and relationships contributed by plugins. Kept when a plugin is disabled or
-- uninstalled, so existing assets of those types remain readable.
CREATE TABLE ares.plugin_asset_catalog (
    plugin_id VARCHAR(255) PRIMARY KEY,
    catalog   JSONB        NOT NULL
);
