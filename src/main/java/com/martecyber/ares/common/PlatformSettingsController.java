package com.martecyber.ares.common;

import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@Tag(name = "Platform")
@RestController
@RequestMapping("/api/v1/admin/settings")
@PreAuthorize("hasRole('MSSP_ADMIN')")
public class PlatformSettingsController {

    private final PlatformSettingsService service;

    public PlatformSettingsController(PlatformSettingsService service) {
        this.service = service;
    }

    @Operation(summary = "Get platform settings", operationId = "getPlatformSettings")
    @GetMapping
    public PlatformSettingsResponse get() {
        return current();
    }

    private PlatformSettingsResponse current() {
        return new PlatformSettingsResponse(service.getTimezone(), service.getPublicUrl());
    }

    @Operation(summary = "Patch (platform settings)", operationId = "patchPlatformSettings")
    @PatchMapping
    public PlatformSettingsResponse patch(@Valid @RequestBody PlatformSettingsRequest body) {
        if (body.timezone() != null) {
            service.setTimezone(body.timezone());
        }
        if (body.publicUrl() != null) {
            service.setPublicUrl(body.publicUrl());
        }
        return current();
    }
}
