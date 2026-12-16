package com.martecyber.ares.findings;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.martecyber.ares.common.NotFoundException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Findings")
@RestController
@RequestMapping("/api/v1/finding-statuses")
public class FindingStatusController {

    private final FindingStatusRepository repo;
    private final FindingStatusTransitionRepository transitionRepo;

    public FindingStatusController(FindingStatusRepository repo,
                                   FindingStatusTransitionRepository transitionRepo) {
        this.repo = repo;
        this.transitionRepo = transitionRepo;
    }

    @Operation(summary = "List finding status", operationId = "listFindingStatus")
    @GetMapping
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<FindingStatusResponse> list() {
        return repo.findAll().stream().map(FindingStatusResponse::of).toList();
    }

    /** Returns the statuses that are valid transition targets from the given status. */
    @Operation(summary = "Transitions (finding status)", operationId = "transitionsFindingStatus")
    @GetMapping("/{findingStatusId}/transitions")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<FindingStatusResponse> transitions(@PathVariable("findingStatusId") Long id) {
        if (!repo.existsById(id)) throw NotFoundException.of("finding_status", id);
        List<Long> toIds = transitionRepo.findToStatusIdsByFromStatusId(id);
        return repo.findAllById(toIds).stream().map(FindingStatusResponse::of).toList();
    }
}
