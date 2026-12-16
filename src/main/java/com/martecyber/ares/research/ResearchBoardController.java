package com.martecyber.ares.research;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.martecyber.ares.common.web.ProjectRef;
import com.martecyber.ares.research.dto.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Research")
@RestController
@RequestMapping("/api/v1/organizations/{orgSlug}/projects/{projectRef}/research-boards")
@PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
public class ResearchBoardController {

    private final ResearchBoardService service;

    public ResearchBoardController(ResearchBoardService service) {
        this.service = service;
    }

    @Operation(summary = "List research boards", operationId = "listResearchBoards")
    @GetMapping
    public List<ResearchBoardSummaryDto> list(@ProjectRef Long projectId,
                                               @RequestParam(defaultValue = "false") boolean archived) {
        return service.list(projectId, archived);
    }

    @Operation(summary = "Create research board", operationId = "createResearchBoard")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ResearchBoardDetailDto create(@ProjectRef Long projectId,
                                          @Valid @RequestBody CreateResearchBoardRequest req) {
        return service.create(projectId, req);
    }

    @Operation(summary = "Get research board", operationId = "getResearchBoard")
    @GetMapping("/{boardId}")
    public ResearchBoardDetailDto get(@ProjectRef Long projectId, @PathVariable("boardId") Long id) {
        return service.get(id);
    }

    @Operation(summary = "Update research board", operationId = "updateResearchBoard")
    @PatchMapping("/{boardId}")
    public ResearchBoardDetailDto update(@ProjectRef Long projectId, @PathVariable("boardId") Long id,
                                          @Valid @RequestBody UpdateResearchBoardRequest req) {
        return service.update(id, req);
    }

    @Operation(summary = "Delete research board", operationId = "deleteResearchBoard")
    @DeleteMapping("/{boardId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@ProjectRef Long projectId, @PathVariable("boardId") Long id) {
        service.delete(id);
    }

    @Operation(summary = "Add detections", operationId = "addDetections")
    @PostMapping("/{boardId}/detections")
    public ResearchBoardDetailDto addDetections(@ProjectRef Long projectId, @PathVariable("boardId") Long id,
                                                 @Valid @RequestBody AddDetectionsRequest req) {
        return service.addDetections(id, req);
    }

    /** Plain removal when neither param is given; moves the detection to another board (existing
     *  or brand new) when one is. */
    @Operation(summary = "Remove detection", operationId = "removeDetectionResearchBoard")
    @DeleteMapping("/{boardId}/detections/{detectionId}")
    public ResearchBoardDetailDto removeDetection(@ProjectRef Long projectId, @PathVariable("boardId") Long id,
                                                   @PathVariable Long detectionId,
                                                   @RequestParam(required = false) Long moveToBoardId,
                                                   @RequestParam(required = false) String newBoardTitle) {
        return service.removeDetection(id, detectionId, moveToBoardId, newBoardTitle);
    }

    @Operation(summary = "Add member (research board)", operationId = "addMemberResearchBoard")
    @PostMapping("/{boardId}/members")
    public ResearchBoardDetailDto addMember(@ProjectRef Long projectId, @PathVariable("boardId") Long id,
                                             @Valid @RequestBody AddResearchBoardMemberRequest req) {
        return service.addMember(id, req);
    }

    @Operation(summary = "Remove member (research board)", operationId = "removeMemberResearchBoard")
    @DeleteMapping("/{boardId}/members/{userId}")
    public ResearchBoardDetailDto removeMember(@ProjectRef Long projectId, @PathVariable("boardId") Long id,
                                                @PathVariable Long userId) {
        return service.removeMember(id, userId);
    }

    /** {@code id} is the source board (deleted); {@code req.targetBoardId} survives with the
     *  merged title/notes/detections/members. */
    @Operation(summary = "Merge (research board)", operationId = "mergeResearchBoard")
    @PostMapping("/{boardId}/merge")
    public ResearchBoardDetailDto merge(@ProjectRef Long projectId, @PathVariable("boardId") Long id,
                                         @Valid @RequestBody MergeResearchBoardsRequest req) {
        return service.merge(id, req.targetBoardId(), req.title());
    }

    /** Called after the escalation wizard has already created/picked the finding+affection and
     *  linked the board's detections to it — see {@link ResearchBoardService#archiveAsAffected}. */
    @Operation(summary = "Escalate (research board)", operationId = "escalateResearchBoard")
    @PostMapping("/{boardId}/escalate")
    public ResearchBoardDetailDto escalate(@ProjectRef Long projectId, @PathVariable("boardId") Long id,
                                            @Valid @RequestBody ArchiveAsAffectedRequest req) {
        return service.archiveAsAffected(id, req.affectionId());
    }

    @Operation(summary = "Not affected (research board)", operationId = "notAffectedResearchBoard")
    @PostMapping("/{boardId}/not-affected")
    public ResearchBoardDetailDto notAffected(@ProjectRef Long projectId, @PathVariable("boardId") Long id,
                                               @Valid @RequestBody(required = false) NotAffectedRequest req) {
        return service.notAffected(id, req != null ? req.note() : null);
    }
}
