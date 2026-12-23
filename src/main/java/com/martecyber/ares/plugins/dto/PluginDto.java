package com.martecyber.ares.plugins.dto;

import java.util.List;
import com.martecyber.ares.plugins.Plugin;

import java.time.OffsetDateTime;

public record PluginDto(
    Long id,
    String pluginId,
    String version,
    String displayName,
    String vendor,
    String license,
    String description,
    String sdkVersion,
    String icon,
    String iconLight,
    String source,
    boolean enabled,
    OffsetDateTime installedAt,
    /** Only filled in the answer to an install: what else was installed, enabled or updated. */
    List<Dependency> dependencies
) {
    /** {@code action} is {@code "installed"}, {@code "enabled"} or {@code "updated"}. */
    public record Dependency(String pluginId, String displayName, String version, String action) {}

    public PluginDto withDependencies(List<Dependency> added) {
        return new PluginDto(id, pluginId, version, displayName, vendor, license, description, sdkVersion,
            icon, iconLight, source, enabled, installedAt, added);
    }

    public static PluginDto from(Plugin p) {
        return new PluginDto(p.getId(), p.getPluginId(), p.getVersion(), p.getDisplayName(),
            p.getVendor(), p.getLicense(), p.getDescription(), p.getSdkVersion(), p.getIcon(),
            p.getIconLight(), p.getSource(), p.isEnabled(), p.getInstalledAt(), List.of());
    }
}
