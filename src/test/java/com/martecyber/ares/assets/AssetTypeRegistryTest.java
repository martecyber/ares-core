package com.martecyber.ares.assets;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.martecyber.ares.aql.registry.FieldDefinitionRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static com.martecyber.ares.assets.AssetLinkSpec.ScopePropagation.FORWARD;
import static com.martecyber.ares.assets.AssetLinkSpec.ScopePropagation.NONE;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class AssetTypeRegistryTest {

    private static final AssetTypeSpec GROUP = new AssetTypeSpec("az_group", "AZRG", "Resource group",
        "pi-folder", "#3080d0", true, "name", List.of());
    private static final AssetTypeSpec RESOURCE = new AssetTypeSpec("az_resource", "AZRES", "Resource",
        "pi-cloud", "#3080d0", true, "name", List.of(new AssetFieldSpec("resourceType", "Type")));
    private static final AssetLinkSpec CONTAINS = new AssetLinkSpec("az_group_resource", "Contains",
        Set.of("az_group"), Set.of("az_resource"), FORWARD);
    private static final AssetLinkSpec DOMAIN = new AssetLinkSpec("az_resource_domain", "Served via",
        Set.of("az_resource"), Set.of(AssetType.DOMAIN), NONE);

    @AfterEach
    void clear() {
        AssetTypeRegistry.clear();
    }

    private static void register(String plugin, List<AssetTypeSpec> types, List<AssetLinkSpec> links, boolean active) {
        AssetTypeRegistry.put(plugin, AssetTypeRegistry.prepare(plugin, types, links), active);
    }

    private static void azure(boolean active) {
        register("azure", List.of(GROUP, RESOURCE), List.of(CONTAINS, DOMAIN), active);
    }

    @Test
    void pluginTypesWorkLikeBuiltInOnes() {
        azure(true);

        assertEquals("AZRES", AssetTypeRegistry.typeCode("az_resource"));
        assertEquals("/subscriptions/abc", AssetIdentifierRules.normalize("az_resource", "/Subscriptions/ABC"));
        assertEquals("apim", AssetIdentifierRules.nameFromMetadata("az_resource", "{\"name\":\"apim\"}"));
        AssetTypeRegistry.validateLink("az_group", "az_group_resource", "az_resource");
        AssetTypeRegistry.validateLink("az_resource", "az_resource_domain", "domain");
        AssetTypeRegistry.validateLink("domain", "domain_a", "ip");
        assertThrows(IllegalArgumentException.class,
            () -> AssetTypeRegistry.validateLink("az_resource", "az_group_resource", "az_group"));
        assertTrue(AssetTypeRegistry.propagatingLinks(true).contains("az_group_resource"));
        assertFalse(AssetTypeRegistry.propagatingLinks(false).contains("az_group_resource"));
        assertTrue(AssetTypeRegistry.linkMatrix().get("az_resource").containsKey("az_resource_domain"));
    }

    @Test
    void aqlKnowsTheTypeAndItsFields() {
        var aql = new AssetAqlRegistry(mock(FieldDefinitionRepository.class));
        assertTrue(aql.field("az_resource.resourceType").isEmpty());

        azure(true);

        assertTrue(aql.field("az_resource.resourceType").isPresent());
        assertTrue(aql.requireField("type").allowedValues().contains("az_resource"));
    }

    @Test
    void aDisabledPluginsTypesStayKnownButNotCreatable() {
        azure(false);

        assertTrue(AssetTypeRegistry.isKnown("az_resource"));
        AssetTypeRegistry.validateLink("az_group", "az_group_resource", "az_resource");
        assertThrows(IllegalArgumentException.class, () -> AssetTypeRegistry.requireCreatable("az_resource"));
    }

    @Test
    void aDependentPluginMayLinkToTheBasePluginsTypes() {
        azure(true);
        var api = new AssetTypeSpec("apim_api", "APIMAPI", "API", null, null, true, null, List.of());

        register("apim", List.of(api), List.of(new AssetLinkSpec("apim_service_api", "Publishes",
            Set.of("az_resource"), Set.of("apim_api"), FORWARD)), true);

        AssetTypeRegistry.validateLink("az_resource", "apim_service_api", "apim_api");
    }

    @Test
    void typesDroppedByANewVersionAreKeptAsRetired() {
        azure(true);

        register("azure", List.of(RESOURCE), List.of(), true);

        assertTrue(AssetTypeRegistry.isKnown("az_group"));
        assertThrows(IllegalArgumentException.class, () -> AssetTypeRegistry.requireCreatable("az_group"));
        AssetTypeRegistry.validateLink("az_group", "az_group_resource", "az_resource");
    }

    @Test
    void rejectsDeclarationsThatClashOrTouchOnlyBuiltInTypes() {
        azure(true);
        var host = new AssetTypeSpec("host", "X1", "X", null, null, false, null, List.of());
        var sameCode = new AssetTypeSpec("other", "AZRG", "X", null, null, false, null, List.of());

        for (var types : List.of(List.of(host), List.of(sameCode), List.of(GROUP))) {
            assertThrows(IllegalArgumentException.class, () -> AssetTypeRegistry.prepare("other", types, List.of()));
        }
        var builtInOnly = new AssetLinkSpec("x_link", "X", Set.of("host"), Set.of("ip"), NONE);
        var unknown = new AssetLinkSpec("y_link", "Y", Set.of("az_resource"), Set.of("nope"), NONE);
        var reused = new AssetLinkSpec("domain_a", "Z", Set.of("az_resource"), Set.of("ip"), NONE);
        for (var link : List.of(builtInOnly, unknown, reused)) {
            assertThrows(IllegalArgumentException.class,
                () -> AssetTypeRegistry.prepare("other", List.of(), List.of(link)));
        }
    }

    @Test
    void theStoredCatalogReadsBack() throws Exception {
        var catalog = AssetTypeRegistry.prepare("azure", List.of(GROUP, RESOURCE), List.of(CONTAINS));
        var json = new ObjectMapper();
        assertEquals(catalog, json.readValue(json.writeValueAsString(catalog), AssetTypeRegistry.Catalog.class));
    }
}
