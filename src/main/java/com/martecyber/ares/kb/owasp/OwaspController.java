package com.martecyber.ares.kb.owasp;

import com.martecyber.ares.jobs.JobQueuedResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.martecyber.ares.common.NotFoundException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import java.util.List;
import java.util.Map;

@Tag(name = "Knowledge base")
@RestController
@RequestMapping("/api/v1/kb/owasp")
public class OwaspController {

    private final OwaspService service;

    public OwaspController(OwaspService service) { this.service = service; }

    @Operation(summary = "List owasps", operationId = "listOwasps")
    @GetMapping
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public List<OwaspEntryResponse> list(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) String aql) {
        // When aql is present, discrete filter params are ignored rather than merged — same
        // coexistence rule as /api/v1/kb/cve?aql=....
        if (aql != null && !aql.isBlank()) return service.findByAql(aql).stream().map(OwaspEntryResponse::of).toList();
        if (q != null && !q.isBlank()) return service.search(q, year).stream().map(OwaspEntryResponse::of).toList();
        return service.findAll(year).stream().map(OwaspEntryResponse::of).toList();
    }

    @Operation(summary = "Get owasp", operationId = "getOwasp")
    @GetMapping("/{owaspId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public OwaspEntryResponse get(@PathVariable("owaspId") String id, @RequestParam(required = false) Integer year) {
        return OwaspEntryResponse.of(service.findById(id, year).orElseThrow(() -> new NotFoundException("OWASP entry not found: " + id)));
    }

    @Operation(summary = "Years (owasp)", operationId = "yearsOwasp")
    @GetMapping("/years")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public List<Integer> years() { return service.availableYears(); }

    @Operation(summary = "Stats (owasp)", operationId = "statsOwasp")
    @GetMapping("/stats")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public OwaspService.SyncStats stats() { return service.stats(); }

    @Operation(summary = "Seed (owasp)", operationId = "seedOwasp")
    @PostMapping("/seed")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<JobQueuedResponse> seed() {
        Long jobId = service.triggerSync();
        return ResponseEntity.accepted().body(new JobQueuedResponse(jobId, "queued"));
    }
}
