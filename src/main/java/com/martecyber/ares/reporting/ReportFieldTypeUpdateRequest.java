package com.martecyber.ares.reporting;

import com.fasterxml.jackson.databind.JsonNode;

/** Fields to change; omitted ones are left as they are. */
public record ReportFieldTypeUpdateRequest(String label, JsonNode description, Integer sortOrder, Boolean required) {}
