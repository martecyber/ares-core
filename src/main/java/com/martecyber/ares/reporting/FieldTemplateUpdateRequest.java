package com.martecyber.ares.reporting;

/** Fields to change; omitted ones are left as they are. */
public record FieldTemplateUpdateRequest(String name, String content, Boolean isDefault) {}
