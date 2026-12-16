package com.martecyber.ares.common.web;

import com.fasterxml.jackson.annotation.JacksonAnnotationsInside;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;

import java.lang.annotation.*;

/**
 * A field of a request body that names something by its complete code and reaches the controller as
 * its id. Pair it with {@code @JsonProperty} to give the field its public name. On a list, every
 * element is a code.
 */
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.METHOD, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
@Documented
@JacksonAnnotationsInside
@JsonDeserialize(using = CodeDeserializer.class)
public @interface ByCode {
    QueryRef.Kind value();
}
