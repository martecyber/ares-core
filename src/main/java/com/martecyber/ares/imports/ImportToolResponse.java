package com.martecyber.ares.imports;

import com.fasterxml.jackson.annotation.JsonInclude;

/** A file format that can be imported. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ImportToolResponse(String toolId, String formatId, String displayName, String[] extensions, String icon, String iconLight) {}
