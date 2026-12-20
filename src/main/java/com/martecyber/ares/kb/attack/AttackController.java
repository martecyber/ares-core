package com.martecyber.ares.kb.attack;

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
@RequestMapping("/api/v1/kb/attack")
public class AttackController {

    private final AttackService service;

    public AttackController(AttackService service) { this.service = service; }

    @Operation(summary = "Tactics (attack)", operationId = "tacticsAttack")
    @GetMapping("/tactics")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public List<AttackTacticResponse> tactics(@RequestParam(defaultValue = "enterprise-attack") String matrix) {
        return service.tacticsByMatrix(matrix).stream().map(AttackTacticResponse::of).toList();
    }

    @Operation(summary = "Techniques (attack)", operationId = "techniquesAttack")
    @GetMapping("/techniques")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public PagedResponse<AttackTechniqueResponse> techniques(
        @RequestParam(defaultValue = "enterprise-attack") String matrix,
        @RequestParam(required = false) String tactic,
        @RequestParam(required = false, defaultValue = "false") boolean subtechniques,
        @RequestParam(required = false) String q,
        @RequestParam(required = false) String aql,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "50") int size
    ) {
        var pageable = PageRequest.of(page, Math.min(size, 200), Sort.by("attackId"));
        // When aql is present, discrete filter params are ignored rather than merged — same
        // coexistence rule as /api/v1/kb/cve?aql=.... Note aql only ever queries AttackTechnique
        // (matrix/tactic filtering is itself expressible in AQL via the matrix/subtechnique fields).
        if (aql != null && !aql.isBlank()) return PagedResponse.of(service.findByAql(aql, pageable), AttackTechniqueResponse::of);
        if (q != null && !q.isBlank()) return PagedResponse.of(service.searchTechniques(matrix, q, pageable), AttackTechniqueResponse::of);
        return PagedResponse.of(service.techniques(matrix, tactic, subtechniques, pageable), AttackTechniqueResponse::of);
    }

    @Operation(summary = "Technique names", operationId = "techniqueNames")
    @GetMapping("/techniques/names")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public List<AttackService.NameDto> techniqueNames(@RequestParam List<String> ids) {
        if (ids == null || ids.isEmpty()) return List.of();
        return service.resolveTechniqueNames(ids);
    }

    // NOTE: /techniques/all and /techniques/names MUST be declared before /techniques/{id}
    // so Spring MVC's literal-path-wins rule is explicit and not order-dependent.
    @Operation(summary = "All techniques", operationId = "allTechniques")
    @GetMapping("/techniques/all")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public List<AttackTechniqueResponse> allTechniques(
        @RequestParam(defaultValue = "enterprise-attack") String matrix
    ) {
        return service.allTechniquesForMatrix(matrix).stream().map(AttackTechniqueResponse::of).toList();
    }

    @Operation(summary = "Get technique", operationId = "getTechnique")
    @GetMapping("/techniques/{techniqueId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public AttackTechniqueResponse getTechnique(
        @PathVariable("techniqueId") String id,
        @RequestParam(defaultValue = "enterprise-attack") String matrix
    ) {
        return AttackTechniqueResponse.of(service.findTechnique(id, matrix)
            .orElseThrow(() -> new NotFoundException("ATT&CK technique not found: " + id)));
    }

    @Operation(summary = "Technique mitigations", operationId = "techniqueMitigations")
    @GetMapping("/techniques/{techniqueId}/mitigations")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public List<AttackMitigationResponse> techniqueMitigations(
        @PathVariable("techniqueId") String id,
        @RequestParam(defaultValue = "enterprise-attack") String matrix
    ) {
        AttackTechnique t = service.findTechnique(id, matrix)
            .orElseThrow(() -> new NotFoundException("ATT&CK technique not found: " + id));
        return service.mitigationsForTechnique(t.getId()).stream().map(AttackMitigationResponse::of).toList();
    }

    @Operation(summary = "Subtechniques", operationId = "subtechniques")
    @GetMapping("/techniques/{techniqueId}/subtechniques")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public List<AttackService.NameDto> subtechniques(
        @PathVariable("techniqueId") String id,
        @RequestParam(defaultValue = "enterprise-attack") String matrix
    ) {
        return service.subtechniquesOf(id, matrix).stream()
            .map(t -> new AttackService.NameDto(t.getAttackId(), t.getName(), t.getMatrix()))
            .toList();
    }

    @Operation(summary = "Mitigations (attack)", operationId = "mitigationsAttack")
    @GetMapping("/mitigations")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public PagedResponse<AttackMitigationResponse> mitigations(
        @RequestParam(defaultValue = "enterprise-attack") String matrix,
        @RequestParam(required = false) String q,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "50") int size
    ) {
        var pageable = PageRequest.of(page, Math.min(size, 200), Sort.by("attackId"));
        if (q != null && !q.isBlank()) return PagedResponse.of(service.searchMitigations(matrix, q, pageable), AttackMitigationResponse::of);
        return PagedResponse.of(service.mitigations(matrix, pageable), AttackMitigationResponse::of);
    }

    @Operation(summary = "All mitigations", operationId = "allMitigations")
    @GetMapping("/mitigations/all")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public List<AttackMitigationResponse> allMitigations(
        @RequestParam(defaultValue = "enterprise-attack") String matrix
    ) {
        return service.allMitigationsForMatrix(matrix).stream().map(AttackMitigationResponse::of).toList();
    }

    @Operation(summary = "Stats (attack)", operationId = "statsAttack")
    @GetMapping("/stats")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public AttackService.SyncStats stats() { return service.stats(); }

    @Operation(summary = "Sync (attack)", operationId = "syncAttack")
    @PostMapping("/sync")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<JobQueuedResponse> sync() {
        Long jobId = service.triggerSync();
        return ResponseEntity.accepted().body(new JobQueuedResponse(jobId, "queued"));
    }
}
