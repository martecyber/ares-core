package com.martecyber.ares.common.web;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.BeanProperty;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.deser.ContextualDeserializer;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;

/** {@link ByCode}: one code, or a list of them when the field is a collection. */
public class CodeDeserializer extends JsonDeserializer<Object> implements ContextualDeserializer {

    private final EntityPaths paths;
    private final QueryRef.Kind kind;
    private final boolean many;

    /** Built by Spring, which Jackson asks for its deserializers. */
    public CodeDeserializer(EntityPaths paths) {
        this(paths, null, false);
    }

    private CodeDeserializer(EntityPaths paths, QueryRef.Kind kind, boolean many) {
        this.paths = paths;
        this.kind = kind;
        this.many = many;
    }

    @Override
    public JsonDeserializer<?> createContextual(DeserializationContext context, BeanProperty property) {
        ByCode annotation = property.getAnnotation(ByCode.class);
        return new CodeDeserializer(paths, annotation.value(),
            Collection.class.isAssignableFrom(property.getType().getRawClass()));
    }

    @Override
    public Object deserialize(JsonParser parser, DeserializationContext context) throws IOException {
        if (!many) return one(parser, context);
        if (!parser.isExpectedStartArrayToken()) {
            return context.reportInputMismatch(this, "Expected a list of codes");
        }
        var ids = new ArrayList<Long>();
        while (parser.nextToken() != JsonToken.END_ARRAY) ids.add(one(parser, context));
        return ids;
    }

    private Long one(JsonParser parser, DeserializationContext context) throws IOException {
        if (parser.currentToken() != JsonToken.VALUE_STRING) {
            return context.reportInputMismatch(this, "Expected %s as text", kind.description.toLowerCase());
        }
        String code = parser.getText().trim();
        var id = paths.idByCode(kind, code);
        if (id.isEmpty()) return context.reportInputMismatch(this, "%s '%s' not found", kind.description, code);
        return id.get();
    }
}
