package com.martecyber.ares.common;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ErrorCodeTest {

    /** Clients branch on these, so renaming a title is a breaking change. */
    @Test
    void codesFollowTitles() {
        assertEquals("not_found", GlobalExceptionHandler.code("Not found"));
        assertEquals("duplicate_name", GlobalExceptionHandler.code("Duplicate name"));
        assertEquals("validation_failed", GlobalExceptionHandler.code("Validation failed"));
        assertEquals("plugin_required", GlobalExceptionHandler.code("Plugin required"));
    }
}
