package com.martecyber.ares.kb.thirdparty;

import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.martecyber.ares.common.PagedResponse;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Set;

@Tag(name = "Knowledge base")
@RestController
@RequestMapping("/api/v1/kb/third-party-entries")
public class KbThirdPartyEntryController {

    private final KbThirdPartyEntryService service;

    public KbThirdPartyEntryController(KbThirdPartyEntryService service) {
        this.service = service;
    }

    @Operation(summary = "List third-party entries", operationId = "listThirdPartyEntries")
    @GetMapping
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public PagedResponse<KbThirdPartyEntryResponse> list(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String kind,
            @RequestParam(required = false) Boolean enabled,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0")   int page,
            @RequestParam(defaultValue = "50")  int size,
            @RequestParam(defaultValue = "value")  String sortBy,
            @RequestParam(defaultValue = "ASC")    String sortDir) {
        Sort.Direction dir = "DESC".equalsIgnoreCase(sortDir) ? Sort.Direction.DESC : Sort.Direction.ASC;
        String col = Set.of("value", "kind", "category", "enabled", "createdAt").contains(sortBy) ? sortBy : "value";
        var pageable = PageRequest.of(page, Math.min(size, 200), Sort.by(dir, col));
        return PagedResponse.of(service.list(category, kind, enabled, q, pageable), KbThirdPartyEntryResponse::of);
    }

    @Operation(summary = "Create kb third party entry", operationId = "createKbThirdPartyEntry")
    @PostMapping
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    @org.springframework.web.bind.annotation.ResponseStatus(org.springframework.http.HttpStatus.CREATED)
    public KbThirdPartyEntryResponse create(@Valid @RequestBody KbThirdPartyEntryRequest body) {
        return KbThirdPartyEntryResponse.of(service.create(body.toEntry()));
    }

    @Operation(summary = "Update kb third party entry", operationId = "updateKbThirdPartyEntry")
    @PutMapping("/{thirdPartyEntryId}")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public KbThirdPartyEntryResponse update(@PathVariable("thirdPartyEntryId") Long id, @Valid @RequestBody KbThirdPartyEntryRequest body) {
        return KbThirdPartyEntryResponse.of(service.update(id, body.toEntry()));
    }

    @Operation(summary = "Enable or disable a third-party entry", operationId = "setThirdPartyEntryEnabled")
    @PatchMapping("/{thirdPartyEntryId}")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<Void> setEnabled(@PathVariable("thirdPartyEntryId") Long id, @Valid @RequestBody EnabledRequest body) {
        service.setEnabled(id, body.enabled());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Delete kb third party entry", operationId = "deleteKbThirdPartyEntry")
    @DeleteMapping("/{thirdPartyEntryId}")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable("thirdPartyEntryId") Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    /** Manual "force reclassify" — creates and immediately runs a platform-wide reclassify Job. */
    @Operation(summary = "Reclassify (kb third party entry)", operationId = "reclassifyKbThirdPartyEntry")
    @PostMapping("/reclassify")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    @org.springframework.web.bind.annotation.ResponseStatus(org.springframework.http.HttpStatus.ACCEPTED)
    public com.martecyber.ares.jobs.JobQueuedResponse reclassify() {
        return new com.martecyber.ares.jobs.JobQueuedResponse(service.reclassifyAsJob(), "queued");
    }

    public record EnabledRequest(@jakarta.validation.constraints.NotNull Boolean enabled) {}
}
