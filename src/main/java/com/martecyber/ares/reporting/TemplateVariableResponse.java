package com.martecyber.ares.reporting;

import com.fasterxml.jackson.annotation.JsonInclude;

/** A placeholder found in a report template. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record TemplateVariableResponse(String variable, String type, boolean resolved, String fieldLabel) {}
