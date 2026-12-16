package com.martecyber.ares.kb.kev;

import com.martecyber.ares.jobs.JobQueuedResponse;
import com.martecyber.ares.common.PagedResponse;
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
@RequestMapping("/api/v1/kb/cisa-kev")
public class CisaKevController {

    private final CisaKevService service;

    public CisaKevController(CisaKevService service) { this.service = service; }

    @Operation(summary = "List cisa kevs", operationId = "listCisaKevs")
    @GetMapping
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public PagedResponse<CveKevDetailResponse> list(
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "50") int size,
        @RequestParam(required = false) String q,
        @RequestParam(defaultValue = "dateAdded") String sortBy,
        @RequestParam(defaultValue = "DESC") String sortDir
    ) {
        String col = "dueDate".equals(sortBy) || "cveId".equals(sortBy) ? sortBy : "dateAdded";
        Sort.Direction dir = "ASC".equalsIgnoreCase(sortDir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        var pageable = PageRequest.of(page, Math.min(size, 200), Sort.by(dir, col));
        if (q != null && !q.isBlank()) return PagedResponse.of(service.search(q, pageable), CveKevDetailResponse::of);
        return PagedResponse.of(service.findAll(pageable), CveKevDetailResponse::of);
    }

    /** Batch lookup — used to flag CVE list rows / references as KEV-listed without an N+1 fetch. */
    @Operation(summary = "Status (cisa kev)", operationId = "statusCisaKev")
    @GetMapping("/status")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public List<CisaKevService.StatusDto> status(@RequestParam List<String> ids) {
        if (ids == null || ids.isEmpty()) return List.of();
        return service.resolveStatus(ids);
    }

    @Operation(summary = "Get cisa kev", operationId = "getCisaKev")
    @GetMapping("/{cisaKevId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public CveKevDetailResponse get(@PathVariable("cisaKevId") String id) {
        return CveKevDetailResponse.of(service.findById(id).orElseThrow(() -> new NotFoundException("CISA KEV entry not found: " + id)));
    }

    @Operation(summary = "Stats (cisa kev)", operationId = "statsCisaKev")
    @GetMapping("/stats")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public CisaKevService.SyncStats stats() { return service.stats(); }

    @Operation(summary = "Sync (cisa kev)", operationId = "syncCisaKev")
    @PostMapping("/sync")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<JobQueuedResponse> sync() {
        Long jobId = service.triggerSync();
        return ResponseEntity.accepted().body(new JobQueuedResponse(jobId, "queued"));
    }

    /** Wipes the existing KEV catalog and re-fetches it from scratch. */
    @Operation(summary = "Sync full (cisa kev)", operationId = "syncFullCisaKev")
    @PostMapping("/sync/full")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<JobQueuedResponse> syncFull() {
        Long jobId = service.triggerFullSync();
        return ResponseEntity.accepted().body(new JobQueuedResponse(jobId, "queued"));
    }
}
