package com.martecyber.ares.tags;

import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import com.martecyber.ares.common.web.OrgRef;
import com.martecyber.ares.tags.dto.UpsertTagRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@Tag(name = "Tags")
@RestController
public class TagController {

    private final TagService service;

    public TagController(TagService service) {
        this.service = service;
    }

    @Operation(operationId = "listOrganizationTags", summary = "List the organization tags")
    @GetMapping("/api/v1/organizations/{orgSlug}/tags")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<TagDto> list(@OrgRef Long orgId) {
        return service.list(orgId);
    }

    @Operation(operationId = "createOrganizationTag", summary = "Create a tag")
    @PostMapping("/api/v1/organizations/{orgSlug}/tags")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ResponseEntity<TagDto> create(@OrgRef Long orgId, @Valid @RequestBody UpsertTagRequest req) {
        TagDto created = service.create(orgId, req);
        return ResponseEntity.created(URI.create("/api/v1/tags/" + created.id())).body(created);
    }

    /** Platform tags — no organization of their own; the only tag tier Exploit/FindingTemplate
     *  (platform-wide catalog entities) can ever receive. Readable by any operator, mutation is
     *  admin-only (see {@link TagService#requirePlatformAdmin}). */
    @Operation(summary = "List platform", operationId = "listPlatform")
    @GetMapping("/api/v1/tags/platform")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<TagDto> listPlatform() {
        return service.listPlatform();
    }

    @Operation(summary = "Create platform", operationId = "createPlatform")
    @PostMapping("/api/v1/tags/platform")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<TagDto> createPlatform(@Valid @RequestBody UpsertTagRequest req) {
        TagDto created = service.createPlatform(req);
        return ResponseEntity.created(URI.create("/api/v1/tags/" + created.id())).body(created);
    }

    @Operation(summary = "Update tag", operationId = "updateTag")
    @PatchMapping("/api/v1/tags/{tagId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public TagDto update(@PathVariable("tagId") Long id, @Valid @RequestBody UpsertTagRequest req) {
        return service.update(id, req);
    }

    @Operation(summary = "Delete tag", operationId = "deleteTag")
    @DeleteMapping("/api/v1/tags/{tagId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ResponseEntity<Void> delete(@PathVariable("tagId") Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
