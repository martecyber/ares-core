package com.martecyber.ares.kb.cwe;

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
import java.util.Set;

@Tag(name = "Knowledge base")
@RestController
@RequestMapping("/api/v1/kb/cwe")
public class CweController {

    private final CweService service;

    public CweController(CweService service) { this.service = service; }

    private static final Set<String> CWE_SORT_FIELDS = Set.of("code", "name", "type", "abstraction", "likelihoodOfExploit");

    @Operation(summary = "List cwes", operationId = "listCwes")
    @GetMapping
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public PagedResponse<CweEntryResponse> list(
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "50") int size,
        @RequestParam(required = false) List<String> type,
        @RequestParam(required = false) List<String> abstraction,
        @RequestParam(required = false) String q,
        @RequestParam(required = false) List<String> likelihoodOfExploit,
        @RequestParam(required = false) String aql,
        @RequestParam(defaultValue = "code") String sortBy,
        @RequestParam(defaultValue = "ASC") String sortDir
    ) {
        String col = CWE_SORT_FIELDS.contains(sortBy) ? sortBy : "code";
        Sort.Direction dir = "DESC".equalsIgnoreCase(sortDir) ? Sort.Direction.DESC : Sort.Direction.ASC;
        var pageable = PageRequest.of(page, Math.min(size, 200), Sort.by(dir, col));
        // When aql is present, discrete filter params are ignored rather than merged — same
        // coexistence rule as /api/v1/kb/cve?aql=....
        if (aql != null && !aql.isBlank()) return PagedResponse.of(service.findByAql(aql, pageable), CweEntryResponse::of);
        return PagedResponse.of(service.filter(q, type, abstraction, likelihoodOfExploit, pageable), CweEntryResponse::of);
    }

    @Operation(summary = "Names (cwe)", operationId = "namesCwe")
    @GetMapping("/names")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public List<CweService.NameDto> names(@RequestParam List<String> ids) {
        if (ids == null || ids.isEmpty()) return List.of();
        return service.resolveNames(ids);
    }

    @Operation(summary = "Get cwe", operationId = "getCwe")
    @GetMapping("/{cweId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public CweEntryResponse get(@PathVariable("cweId") String id) {
        return CweEntryResponse.of(service.findById(id).orElseThrow(() -> new NotFoundException("CWE not found: " + id)));
    }

    @Operation(summary = "Stats (cwe)", operationId = "statsCwe")
    @GetMapping("/stats")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public CweService.SyncStats stats() { return service.stats(); }

    @Operation(summary = "Sync (cwe)", operationId = "syncCwe")
    @PostMapping("/sync")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<JobQueuedResponse> sync() {
        Long jobId = service.triggerSync();
        return ResponseEntity.accepted().body(new JobQueuedResponse(jobId, "queued"));
    }
}
