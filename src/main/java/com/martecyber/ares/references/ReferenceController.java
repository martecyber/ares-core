package com.martecyber.ares.references;

import com.martecyber.ares.common.web.QueryRef;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.martecyber.ares.common.PagedResponse;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@Tag(name = "Knowledge base")
@RestController
@RequestMapping("/api/v1/reference-catalogs")
public class ReferenceController {

    private final ReferenceService service;

    public ReferenceController(ReferenceService service) {
        this.service = service;
    }

    @Operation(summary = "List catalogs", operationId = "listCatalogs")
    @GetMapping
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public PagedResponse<ReferenceCatalogResponse> listCatalogs(
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "50") int size
    ) {
        return PagedResponse.of(service.listCatalogs(page, size), ReferenceCatalogResponse::of);
    }

    @Operation(summary = "Get catalog (reference)", operationId = "getCatalogReference")
    @GetMapping("/{referenceCatalogId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ReferenceCatalogResponse getCatalog(@PathVariable("referenceCatalogId") Long id) {
        return ReferenceCatalogResponse.of(service.getCatalog(id));
    }

    @Operation(summary = "Create catalog (reference)", operationId = "createCatalogReference")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ReferenceCatalogResponse createCatalog(@Valid @RequestBody CreateCatalogRequest req) {
        return ReferenceCatalogResponse.of(service.createCatalog(req.code(), req.title(), req.metadata()));
    }

    @Operation(summary = "Delete catalog (reference)", operationId = "deleteCatalogReference")
    @DeleteMapping("/{referenceCatalogId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public void deleteCatalog(@PathVariable("referenceCatalogId") Long id) {
        service.deleteCatalog(id);
    }

    @Operation(summary = "List entries (reference)", operationId = "listEntriesReference")
    @GetMapping("/{catalogId}/entries")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public PagedResponse<ReferenceEntryResponse> listEntries(
        @PathVariable Long catalogId,
        @RequestParam(required = false) String search,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "50") int size
    ) {
        return PagedResponse.of(service.listEntries(catalogId, search, page, size), ReferenceEntryResponse::of);
    }

    @Operation(summary = "Get entry (reference)", operationId = "getEntryReference")
    @GetMapping("/{catalogId}/entries/{entryId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ReferenceEntryResponse getEntry(@PathVariable Long catalogId, @PathVariable Long entryId) {
        return ReferenceEntryResponse.of(service.getEntry(entryId));
    }

    @Operation(summary = "Find or create entry", operationId = "findOrCreateEntry")
    @PostMapping("/{catalogId}/entries/find-or-create")
    @ResponseStatus(HttpStatus.OK)
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ReferenceEntryResponse findOrCreateEntry(@PathVariable Long catalogId,
                                            @Valid @RequestBody CreateEntryRequest req) {
        return ReferenceEntryResponse.of(service.findOrCreateEntry(catalogId, req.title(), req.description()));
    }

    @Operation(summary = "Create entry (reference)", operationId = "createEntryReference")
    @PostMapping("/{catalogId}/entries")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<ReferenceEntryResponse> createEntry(@PathVariable Long catalogId,
                                                      @Valid @RequestBody CreateEntryRequest req) {
        ReferenceEntry created = service.createEntry(catalogId, req.title(), req.description());
        return ResponseEntity.created(
            URI.create("/api/v1/reference-catalogs/" + catalogId + "/entries/" + created.getId())
        ).body(ReferenceEntryResponse.of(created));
    }

    @Operation(summary = "Delete entry (reference)", operationId = "deleteEntryReference")
    @DeleteMapping("/{catalogId}/entries/{entryId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public void deleteEntry(@PathVariable Long catalogId, @PathVariable Long entryId) {
        service.deleteEntry(entryId);
    }

    @Operation(summary = "Add finding (reference)", operationId = "addFindingReference")
    @PostMapping("/{catalogId}/entries/{entryId}/findings/{findingCode}")
    @ResponseStatus(HttpStatus.OK)
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ReferenceEntryResponse addFinding(@PathVariable Long catalogId, @PathVariable Long entryId,
                                     @QueryRef(value = QueryRef.Kind.FINDING, name = "findingCode", path = true) Long findingId) {
        return ReferenceEntryResponse.of(service.addFinding(entryId, findingId));
    }

    @Operation(summary = "Remove finding (reference)", operationId = "removeFindingReference")
    @DeleteMapping("/{catalogId}/entries/{entryId}/findings/{findingCode}")
    @ResponseStatus(HttpStatus.OK)
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ReferenceEntryResponse removeFinding(@PathVariable Long catalogId, @PathVariable Long entryId,
                                        @QueryRef(value = QueryRef.Kind.FINDING, name = "findingCode", path = true) Long findingId) {
        return ReferenceEntryResponse.of(service.removeFinding(entryId, findingId));
    }

    @Operation(summary = "Add detection", operationId = "addDetectionReference")
    @PostMapping("/{catalogId}/entries/{entryId}/detections/{detectionId}")
    @ResponseStatus(HttpStatus.OK)
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ReferenceEntryResponse addDetection(@PathVariable Long catalogId, @PathVariable Long entryId,
                                       @PathVariable Long detectionId) {
        return ReferenceEntryResponse.of(service.addDetection(entryId, detectionId));
    }

    @Operation(summary = "Remove detection", operationId = "removeDetectionReference")
    @DeleteMapping("/{catalogId}/entries/{entryId}/detections/{detectionId}")
    @ResponseStatus(HttpStatus.OK)
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ReferenceEntryResponse removeDetection(@PathVariable Long catalogId, @PathVariable Long entryId,
                                          @PathVariable Long detectionId) {
        return ReferenceEntryResponse.of(service.removeDetection(entryId, detectionId));
    }

    @Operation(summary = "Add template (reference)", operationId = "addTemplateReference")
    @PostMapping("/{catalogId}/entries/{entryId}/templates/{templateId}")
    @ResponseStatus(HttpStatus.OK)
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ReferenceEntryResponse addTemplate(@PathVariable Long catalogId, @PathVariable Long entryId,
                                      @PathVariable Long templateId) {
        return ReferenceEntryResponse.of(service.addFindingTemplate(entryId, templateId));
    }

    @Operation(summary = "Remove template", operationId = "removeTemplate")
    @DeleteMapping("/{catalogId}/entries/{entryId}/templates/{templateId}")
    @ResponseStatus(HttpStatus.OK)
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ReferenceEntryResponse removeTemplate(@PathVariable Long catalogId, @PathVariable Long entryId,
                                         @PathVariable Long templateId) {
        return ReferenceEntryResponse.of(service.removeFindingTemplate(entryId, templateId));
    }

    // ── Plain URL references ─────────────────────────────────────────────────────

    @Operation(summary = "Create url entry", operationId = "createUrlEntry")
    @PostMapping("/url-entries")
    @ResponseStatus(HttpStatus.OK)
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ReferenceEntryResponse createUrlEntry(@Valid @RequestBody CreateUrlEntryRequest req) {
        return ReferenceEntryResponse.of(service.findOrCreateUrlEntry(req.url(), req.title()));
    }

    @Operation(summary = "Get favicon (reference)", operationId = "getFaviconReference")
    @GetMapping("/entries/{entryId}/favicon")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ResponseEntity<byte[]> getFavicon(@PathVariable Long entryId) {
        ReferenceService.Favicon favicon = service.getFavicon(entryId);
        if (favicon == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(favicon.contentType()))
            .cacheControl(org.springframework.http.CacheControl.maxAge(java.time.Duration.ofDays(7)).cachePublic())
            .body(favicon.bytes());
    }

    record CreateCatalogRequest(@NotBlank String code, @NotBlank String title, String metadata) {}
    record CreateEntryRequest(@NotBlank String title, String description) {}
    record CreateUrlEntryRequest(@NotBlank String url, String title) {}
}
