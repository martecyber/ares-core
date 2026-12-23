package com.martecyber.ares.assets;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Every asset type and relationship this instance knows: the built-in ones ({@link AssetType},
 * {@link AssetLinkType}) plus those contributed by plugins. Static because the validation that
 * needs it is; {@link PluginAssetCatalogService} is its only writer.
 *
 * <p>A plugin that is disabled or uninstalled stays <em>known</em> — its assets keep their codes,
 * relationships and scope propagation — but no new asset of its types can be created by hand.
 */
public final class AssetTypeRegistry {

    /** Retired entries are ones a newer plugin version stopped declaring. */
    public record Catalog(List<AssetTypeSpec> types, List<AssetLinkSpec> links,
                          List<AssetTypeSpec> retiredTypes, List<AssetLinkSpec> retiredLinks) {
        public Catalog {
            types = types == null ? List.of() : List.copyOf(types);
            links = links == null ? List.of() : List.copyOf(links);
            retiredTypes = retiredTypes == null ? List.of() : List.copyOf(retiredTypes);
            retiredLinks = retiredLinks == null ? List.of() : List.copyOf(retiredLinks);
        }
    }

    private record Entry(Catalog catalog, boolean active) {}

    /** Plugin identifiers can be long resource paths, unlike most hand-typed ones. */
    public static final int PLUGIN_IDENTIFIER_MAX_LENGTH = 2048;

    private static final Pattern KEY = Pattern.compile("^[a-z][a-z0-9_]{1,49}$");
    private static final Pattern CODE = Pattern.compile("^[A-Z][A-Z0-9]{1,9}$");
    private static final Pattern FIELD = Pattern.compile("^[A-Za-z][A-Za-z0-9_]{0,49}$");
    private static final Pattern COLOR = Pattern.compile("^#[0-9a-fA-F]{6}$");
    private static final Pattern ICON = Pattern.compile("^pi-[a-z0-9-]{1,40}$");
    private static final Set<String> FIELD_TYPES = Set.of("string", "number", "boolean", "enum");

    private static volatile Map<String, Entry> catalogs = Map.of();

    private AssetTypeRegistry() {}

    // ── Writing ──────────────────────────────────────────────────────────────

    static synchronized void put(String pluginId, Catalog catalog, boolean active) {
        Map<String, Entry> next = new LinkedHashMap<>(catalogs);
        next.put(pluginId, new Entry(catalog, active));
        catalogs = next;
    }

    static synchronized void deactivate(String pluginId) {
        Entry e = catalogs.get(pluginId);
        if (e != null) put(pluginId, e.catalog(), false);
    }

    static synchronized void clear() {
        catalogs = Map.of();
    }

    static Catalog catalog(String pluginId) {
        Entry e = catalogs.get(pluginId);
        return e == null ? null : e.catalog();
    }

    /** What {@code pluginId}'s next catalog would be: the declared entries, keeping as retired
     *  whatever it declared before and no longer does. Nothing is changed.
     *  @throws IllegalArgumentException if a declaration is invalid or clashes with another one */
    public static Catalog prepare(String pluginId, List<AssetTypeSpec> types, List<AssetLinkSpec> links) {
        Set<String> typeKeys = new HashSet<>(AssetType.ALL);
        Set<String> codes = new HashSet<>(AssetType.TYPE_CODES.values());
        Set<String> linkKeys = new HashSet<>();
        AssetLinkType.matrix().values().forEach(m -> linkKeys.addAll(m.keySet()));
        Set<String> pluginTypes = new HashSet<>();
        catalogs.forEach((id, e) -> {
            if (id.equals(pluginId)) return;
            all(e.catalog()).forEach(t -> {
                typeKeys.add(t.key());
                codes.add(t.code());
                pluginTypes.add(t.key());
            });
            allLinks(e.catalog()).forEach(l -> linkKeys.add(l.key()));
        });

        for (AssetTypeSpec t : types) {
            require(t.key() != null && KEY.matcher(t.key()).matches(), "Invalid asset type key '" + t.key() + "'");
            require(typeKeys.add(t.key()), "Asset type '" + t.key() + "' already exists");
            require(t.code() != null && CODE.matcher(t.code()).matches(), "Invalid asset code '" + t.code() + "'");
            require(codes.add(t.code()), "Asset code '" + t.code() + "' is already used");
            require(t.label() != null && !t.label().isBlank(), "Asset type '" + t.key() + "' needs a label");
            require(t.icon() == null || ICON.matcher(t.icon()).matches(), "Invalid icon for '" + t.key() + "'");
            require(t.color() == null || COLOR.matcher(t.color()).matches(), "Invalid color for '" + t.key() + "'");
            Set<String> fieldKeys = new HashSet<>();
            for (AssetFieldSpec f : t.fields()) {
                require(f.key() != null && FIELD.matcher(f.key()).matches() && fieldKeys.add(f.key()),
                    "Invalid or repeated field '" + f.key() + "' in '" + t.key() + "'");
                require(FIELD_TYPES.contains(f.dataType()), "Unknown data type '" + f.dataType() + "'");
            }
            pluginTypes.add(t.key());
        }
        for (AssetLinkSpec l : links) {
            require(l.key() != null && KEY.matcher(l.key()).matches(), "Invalid relationship key '" + l.key() + "'");
            require(linkKeys.add(l.key()), "Relationship '" + l.key() + "' already exists");
            require(!l.fromTypes().isEmpty() && !l.toTypes().isEmpty(), "Relationship '" + l.key() + "' needs both ends");
            for (String type : union(l.fromTypes(), l.toTypes())) {
                require(typeKeys.contains(type), "Relationship '" + l.key() + "' refers to unknown type '" + type + "'");
            }
            require(pluginTypes.containsAll(l.fromTypes()) || pluginTypes.containsAll(l.toTypes()),
                "Relationship '" + l.key() + "' must have only plugin types on at least one end");
        }

        Catalog previous = catalog(pluginId);
        if (previous == null) return new Catalog(types, links, List.of(), List.of());
        Set<String> declared = new HashSet<>();
        types.forEach(t -> declared.add(t.key()));
        links.forEach(l -> declared.add(l.key()));
        return new Catalog(types, links,
            all(previous).stream().filter(t -> !declared.contains(t.key())).toList(),
            allLinks(previous).stream().filter(l -> !declared.contains(l.key())).toList());
    }

    private static void require(boolean ok, String message) {
        if (!ok) throw new IllegalArgumentException(message);
    }

    private static Set<String> union(Set<String> a, Set<String> b) {
        Set<String> out = new HashSet<>(a);
        out.addAll(b);
        return out;
    }

    private static List<AssetTypeSpec> all(Catalog c) {
        List<AssetTypeSpec> out = new ArrayList<>(c.types());
        out.addAll(c.retiredTypes());
        return out;
    }

    private static List<AssetLinkSpec> allLinks(Catalog c) {
        List<AssetLinkSpec> out = new ArrayList<>(c.links());
        out.addAll(c.retiredLinks());
        return out;
    }

    // ── Types ────────────────────────────────────────────────────────────────

    public record PluginType(String pluginId, AssetTypeSpec spec, boolean active) {}

    public static List<PluginType> pluginTypes() {
        List<PluginType> out = new ArrayList<>();
        catalogs.forEach((id, e) -> {
            e.catalog().types().forEach(t -> out.add(new PluginType(id, t, e.active())));
            e.catalog().retiredTypes().forEach(t -> out.add(new PluginType(id, t, false)));
        });
        return out;
    }

    /** The plugin definition of {@code type}; null for a built-in or unknown one. */
    public static PluginType pluginType(String type) {
        if (type == null || AssetType.ALL.contains(type)) return null;
        for (PluginType t : pluginTypes()) {
            if (t.spec().key().equals(type)) return t;
        }
        return null;
    }

    public static boolean isKnown(String type) {
        return type != null && (AssetType.ALL.contains(type) || pluginType(type) != null);
    }

    /** @throws IllegalArgumentException when a new asset of {@code type} must not be entered. */
    public static void requireCreatable(String type) {
        PluginType t = pluginType(type);
        require(AssetType.ALL.contains(type) || (t != null && t.active()),
            "Asset type '" + type + "' is not available — is its plugin enabled?");
    }

    public static List<String> allTypeKeys() {
        List<String> out = new ArrayList<>(AssetType.ALL);
        pluginTypes().forEach(t -> out.add(t.spec().key()));
        out.sort(null);
        return out;
    }

    public static String typeCode(String type) {
        PluginType t = pluginType(type);
        return t != null ? t.spec().code() : AssetType.typeCode(type);
    }

    /** Canonical identifier of a plugin type's asset; anything else is returned as is. */
    public static String canonicalIdentifier(String type, String identifier) {
        PluginType t = pluginType(type);
        if (t == null || identifier == null || !t.spec().lowercaseIdentifier()) return identifier;
        return identifier.toLowerCase(java.util.Locale.ROOT);
    }

    // ── Relationships ────────────────────────────────────────────────────────

    public static List<AssetLinkSpec> pluginLinks() {
        List<AssetLinkSpec> out = new ArrayList<>();
        catalogs.values().forEach(e -> out.addAll(allLinks(e.catalog())));
        return out;
    }

    /** from-type → link-type → allowed to-types, built-in and plugin ones together. */
    public static Map<String, Map<String, Set<String>>> linkMatrix() {
        Map<String, Map<String, Set<String>>> out = new LinkedHashMap<>();
        AssetLinkType.matrix().forEach((from, byLink) -> out.put(from, new LinkedHashMap<>(byLink)));
        for (AssetLinkSpec l : pluginLinks()) {
            for (String from : l.fromTypes()) {
                out.computeIfAbsent(from, k -> new LinkedHashMap<>()).put(l.key(), l.toTypes());
            }
        }
        return out;
    }

    public static void validateLink(String fromType, String linkType, String toType) {
        for (AssetLinkSpec l : pluginLinks()) {
            if (!l.key().equals(linkType)) continue;
            require(l.fromTypes().contains(fromType) && l.toTypes().contains(toType),
                "Link type '" + linkType + "' cannot go from '" + fromType + "' to '" + toType + "'");
            return;
        }
        AssetLinkType.validate(fromType, linkType, toType);
    }

    /** As {@link AssetLinkType#expectedTypes}; null when a plugin link allows several types. */
    public static String[] expectedTypes(String linkType) {
        String[] builtIn = AssetLinkType.expectedTypes(linkType);
        if (builtIn != null) return builtIn;
        for (AssetLinkSpec l : pluginLinks()) {
            if (l.key().equals(linkType) && l.fromTypes().size() == 1 && l.toTypes().size() == 1) {
                return new String[]{ l.fromTypes().iterator().next(), l.toTypes().iterator().next() };
            }
        }
        return null;
    }

    /** Plugin links along which scope travels from source to target ({@code forward}) or back. */
    public static Set<String> propagatingLinks(boolean forward) {
        var wanted = forward ? AssetLinkSpec.ScopePropagation.FORWARD : AssetLinkSpec.ScopePropagation.REVERSE;
        Set<String> out = new HashSet<>();
        for (AssetLinkSpec l : pluginLinks()) {
            if (l.propagation() == wanted || l.propagation() == AssetLinkSpec.ScopePropagation.BOTH) out.add(l.key());
        }
        return out;
    }
}
