package com.martecyber.ares.kb.kev;

import com.martecyber.ares.common.ConfiguredResponse;
import com.martecyber.ares.jobs.JobQueuedResponse;
import com.martecyber.ares.common.PagedResponse;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.martecyber.ares.common.NotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Tag(name = "Knowledge base")
@RestController
@RequestMapping("/api/v1/kb/vulncheck-kev")
public class VulnCheckKevController {

    private final VulnCheckKevService service;

    public VulnCheckKevController(VulnCheckKevService service) { this.service = service; }

    @Operation(summary = "List vuln check kevs", operationId = "listVulnCheckKevs")
    @GetMapping
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public PagedResponse<CveKevDetailResponse> list(
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "50") int size,
        @RequestParam(required = false) String q,
        @RequestParam(defaultValue = "syncedAt") String sortBy,
        @RequestParam(defaultValue = "DESC") String sortDir
    ) {
        String col = "dueDate".equals(sortBy) ? sortBy : "syncedAt";
        Sort.Direction dir = "ASC".equalsIgnoreCase(sortDir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        var pageable = PageRequest.of(page, Math.min(size, 200), Sort.by(dir, col));
        if (q != null && !q.isBlank()) return PagedResponse.of(service.search(q, pageable), CveKevDetailResponse::of);
        return PagedResponse.of(service.findAll(pageable), CveKevDetailResponse::of);
    }

    /** Batch lookup — used to flag CVE list rows / references as VulnCheck-KEV-listed. */
    @Operation(summary = "Status (vuln check kev)", operationId = "statusVulnCheckKev")
    @GetMapping("/status")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public List<VulnCheckKevService.StatusDto> status(@RequestParam List<String> ids) {
        if (ids == null || ids.isEmpty()) return List.of();
        return service.resolveStatus(ids);
    }

    @Operation(summary = "Get vuln check kev", operationId = "getVulnCheckKev")
    @GetMapping("/{vulncheckKevId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public CveKevDetailResponse get(@PathVariable("vulncheckKevId") String id) {
        return CveKevDetailResponse.of(service.findByCve(id).orElseThrow(() -> new NotFoundException("VulnCheck KEV entry not found: " + id)));
    }

    @Operation(summary = "Stats (vuln check kev)", operationId = "statsVulnCheckKev")
    @GetMapping("/stats")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public VulnCheckKevService.SyncStats stats() { return service.stats(); }

    public record ApiKeyRequest(String apiKey) {}

    /** Write-only — the stored key is never returned by any endpoint. */
    @Operation(summary = "Set api key (vuln check kev)", operationId = "setApiKeyVulnCheckKev")
    @PutMapping("/api-key")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<ConfiguredResponse> setApiKey(@Valid @RequestBody ApiKeyRequest req) {
        if (req.apiKey() == null || req.apiKey().isBlank())
            throw new IllegalArgumentException("apiKey must not be blank");
        service.setApiKey(req.apiKey().trim());
        return ResponseEntity.ok(new ConfiguredResponse(true));
    }

    @Operation(summary = "Sync (vuln check kev)", operationId = "syncVulnCheckKev")
    @PostMapping("/sync")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<JobQueuedResponse> sync() {
        Long jobId = service.triggerSync();
        return ResponseEntity.accepted().body(new JobQueuedResponse(jobId, "queued"));
    }

    /** Wipes the existing VulnCheck KEV catalog and re-fetches it from scratch. */
    @Operation(summary = "Sync full (vuln check kev)", operationId = "syncFullVulnCheckKev")
    @PostMapping("/sync/full")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<JobQueuedResponse> syncFull() {
        Long jobId = service.triggerFullSync();
        return ResponseEntity.accepted().body(new JobQueuedResponse(jobId, "queued"));
    }
}
