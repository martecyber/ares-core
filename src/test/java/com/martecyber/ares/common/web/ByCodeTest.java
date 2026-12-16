package com.martecyber.ares.common.web;

import com.fasterxml.jackson.databind.BeanProperty;
import com.fasterxml.jackson.databind.DeserializationConfig;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.cfg.HandlerInstantiator;
import com.fasterxml.jackson.databind.introspect.Annotated;
import com.martecyber.ares.findings.dto.CreateFindingRequest;
import com.martecyber.ares.jobs.dto.CreateJobRequest;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ByCodeTest {

    private final EntityPaths paths = mock(EntityPaths.class);

    /** What Spring does in the application: build the deserializer with its collaborators. */
    private final ObjectMapper mapper = new ObjectMapper().addHandler(new RetiredBodyFields());

    ByCodeTest() {
        mapper.setHandlerInstantiator(new HandlerInstantiator() {
            @Override
            public JsonDeserializer<?> deserializerInstance(DeserializationConfig c, Annotated a, Class<?> type) {
                return type == CodeDeserializer.class ? new CodeDeserializer(paths) : null;
            }
            @Override public com.fasterxml.jackson.databind.KeyDeserializer keyDeserializerInstance(DeserializationConfig c, Annotated a, Class<?> t) { return null; }
            @Override public com.fasterxml.jackson.databind.JsonSerializer<?> serializerInstance(com.fasterxml.jackson.databind.SerializationConfig c, Annotated a, Class<?> t) { return null; }
            @Override public com.fasterxml.jackson.databind.jsontype.TypeResolverBuilder<?> typeResolverBuilderInstance(com.fasterxml.jackson.databind.cfg.MapperConfig<?> c, Annotated a, Class<?> t) { return null; }
            @Override public com.fasterxml.jackson.databind.jsontype.TypeIdResolver typeIdResolverInstance(com.fasterxml.jackson.databind.cfg.MapperConfig<?> c, Annotated a, Class<?> t) { return null; }
        });
    }

    @Test
    void codesArriveAsIds() throws Exception {
        when(paths.idByCode(QueryRef.Kind.PROJECT, "ACME-P1")).thenReturn(Optional.of(7L));
        when(paths.idByCode(QueryRef.Kind.ASSET, "ACME-AS-1")).thenReturn(Optional.of(11L));
        when(paths.idByCode(QueryRef.Kind.ASSET, "ACME-AS-2")).thenReturn(Optional.of(12L));

        var request = mapper.readValue("""
            {"project":"ACME-P1","title":"t","affection":{"affects":["ACME-AS-1","ACME-AS-2"]}}""",
            CreateFindingRequest.class);

        assertEquals(7L, request.projectId());
        assertEquals(List.of(11L, 12L), request.affection().affectsIds());
        assertNull(request.affection().detectedAtIds());
    }

    @Test
    void unknownCodesAndNumbersAreRefused() {
        when(paths.idByCode(QueryRef.Kind.PROJECT, "NOPE")).thenReturn(Optional.empty());

        var unknown = assertThrows(Exception.class,
            () -> mapper.readValue("{\"type\":\"x\",\"project\":\"NOPE\"}", CreateJobRequest.class));
        assertTrue(unknown.getMessage().contains("Project code 'NOPE' not found"), unknown.getMessage());

        assertThrows(Exception.class,
            () -> mapper.readValue("{\"type\":\"x\",\"project\":7}", CreateJobRequest.class));
    }

    /** Ignoring it would create a job for no project at all. */
    @Test
    void theOldIdFieldIsRefusedRatherThanIgnored() {
        var old = assertThrows(Exception.class,
            () -> mapper.readValue("{\"type\":\"x\",\"projectId\":7}", CreateJobRequest.class));
        assertTrue(old.getMessage().contains("use 'project' with a code"), old.getMessage());
    }
}
