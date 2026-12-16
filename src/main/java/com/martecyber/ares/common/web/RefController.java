package com.martecyber.ares.common.web;

import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * Internal helper for the UI: where a resource known only by its numeric id lives. Needed while
 * some responses still reference findings and assets by id; hidden from the published spec.
 */
@Hidden
@Tag(name = "References")
@RestController
@RequestMapping("/api/v1/refs")
public class RefController {

    public record RefDto(Long id, String path, String code) {}

    private final EntityPaths paths;

    public RefController(EntityPaths paths) {
        this.paths = paths;
    }

    @Operation(summary = "Path of a resource known by id", operationId = "locateById")
    @GetMapping("/{kind}/{entityId}")
    @PreAuthorize("isAuthenticated()")
    public RefDto locate(@PathVariable String kind, @PathVariable Long entityId) {
        String path = paths.pathOf(kind, entityId);
        return new RefDto(entityId, path, paths.codeOf(kind, entityId));
    }

    @Operation(summary = "Resolve a code relative to an organization", operationId = "locateByCode")
    @GetMapping("/{kind}")
    @PreAuthorize("isAuthenticated()")
    public RefDto lookUp(@PathVariable String kind, @RequestParam String organization,
                         @RequestParam(required = false) String project, @RequestParam String ref) {
        Long id = paths.idOf(kind, organization, project, ref);
        // pathOf checks that the resource found belongs to an organization the caller can see
        String path = paths.pathOf(kind, id);
        return new RefDto(id, path, paths.codeOf(kind, id));
    }
}
