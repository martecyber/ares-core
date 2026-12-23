package com.martecyber.ares.assets.dto;

import com.martecyber.ares.assets.AssetFieldSpec;

import java.util.List;

/** Plugin-contributed asset types and relationship labels; built-in ones ship with the UI. */
public record AssetTypeCatalogDto(List<Type> types, List<Link> links) {

    /** {@code active} is false when the plugin is disabled or gone: shown, but not creatable. */
    public record Type(String key, String code, String label, String icon, String color,
                       boolean active, List<AssetFieldSpec> fields) {}

    public record Link(String linkType, String label) {}
}
