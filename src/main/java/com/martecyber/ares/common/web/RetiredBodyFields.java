package com.martecyber.ares.common.web;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.deser.DeserializationProblemHandler;

import java.io.IOException;

/**
 * Refuses the old id spelling of a {@link ByCode} field. Ignoring it would silently drop the scope of
 * a request: a job or a grant meant for one project would be created for none.
 */
public class RetiredBodyFields extends DeserializationProblemHandler {

    @Override
    public boolean handleUnknownProperty(DeserializationContext context, JsonParser parser,
                                         JsonDeserializer<?> deserializer, Object beanOrClass, String name)
            throws IOException {
        Class<?> type = beanOrClass instanceof Class<?> c ? c : beanOrClass.getClass();
        String current = publicName(type, name);
        if (current.equals(name)) return false;
        context.reportInputMismatch(type, "Unknown field '%s': use '%s' with a code", name, current);
        return true;
    }

    /** What a field of a request is called in JSON: its own name unless it is a renamed code field. */
    public static String publicName(Class<?> type, String field) {
        try {
            var declared = type.getDeclaredField(field);
            var renamed = declared.getAnnotation(JsonProperty.class);
            return declared.isAnnotationPresent(ByCode.class) && renamed != null ? renamed.value() : field;
        } catch (NoSuchFieldException e) {
            return field;
        }
    }
}
