package com.martecyber.ares.findings;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.martecyber.ares.common.web.QueryRef;
import com.martecyber.ares.common.web.FindingRef;
import com.martecyber.ares.common.web.ProjectRef;
import com.martecyber.ares.common.PagedResponse;
import com.martecyber.ares.findings.dto.*;
import com.martecyber.ares.findings.templates.FindingTemplateDto;
import com.martecyber.ares.projects.rules.ReportRecipientRuleService;
import com.martecyber.ares.reporting.FindingEmailReportService;
import com.martecyber.ares.reporting.dto.EmailPreviewDto;
import com.martecyber.ares.reporting.dto.SendEmailReportRequest;
import com.martecyber.ares.reporting.dto.SuggestedRecipientsDto;

import java.util.List;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@Tag(name = "Findings")
@RestController
@RequestMapping("/api/v1")
public class FindingController {

    private final FindingService service;
    private final FindingEmailReportService emailReportSvc;
    private final ReportRecipientRuleService recipientRuleSvc;

    public FindingController(FindingService service, FindingEmailReportService emailReportSvc,
                              ReportRecipientRuleService recipientRuleSvc) {
        this.service = service;
        this.emailReportSvc = emailReportSvc;
        this.recipientRuleSvc = recipientRuleSvc;
    }

    @Operation(summary = "List field types", operationId = "listFieldTypes")
    @GetMapping("/findings/field-types")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public List<FindingFieldTypeDto> listFieldTypes() {
        return service.listFieldTypes();
    }

    @Operation(summary = "Create field type", operationId = "createFieldType")
    @PostMapping("/findings/field-types")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<FindingFieldTypeDto> createFieldType(
        @Valid @RequestBody CreateFindingFieldTypeRequest req
    ) {
        FindingFieldTypeDto created = service.createFieldType(req);
        return ResponseEntity.created(URI.create("/api/v1/findings/field-types/" + created.id())).body(created);
    }

    @Operation(summary = "Update field type", operationId = "updateFieldType")
    @PatchMapping("/findings/field-types/{fieldTypeId}")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public FindingFieldTypeDto updateFieldType(@PathVariable("fieldTypeId") Long id,
                                               @Valid @RequestBody UpdateFindingFieldTypeRequest req) {
        return service.updateFieldType(id, req);
    }

    @Operation(summary = "Delete field type", operationId = "deleteFieldType")
    @DeleteMapping("/findings/field-types/{fieldTypeId}")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<Void> deleteFieldType(@PathVariable("fieldTypeId") Long id) {
        service.deleteFieldType(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "List score types", operationId = "listScoreTypes")
    @GetMapping("/findings/score-types")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public List<FindingScoreTypeDto> listScoreTypes() {
        return service.listScoreTypes();
    }

    @Operation(summary = "List statuses", operationId = "listStatuses")
    @GetMapping("/findings/statuses")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public List<FindingStatusDto> listStatuses() {
        return service.listStatuses();
    }

    @Operation(summary = "List findings", operationId = "listFindings")
    @GetMapping("/findings")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public PagedResponse<FindingDto> list(
        @QueryRef(QueryRef.Kind.PROJECT) List<Long> projectIds,
        @QueryRef(QueryRef.Kind.ORGANIZATION) Long organizationId,
        @RequestParam(defaultValue = "false") boolean includeDrafts,
        @RequestParam(required = false) List<String> severity,
        @RequestParam(required = false) List<Long> statusId,
        @RequestParam(required = false) String iterationLabel,
        @RequestParam(required = false) String q,
        @RequestParam(required = false) String aql,
        @RequestParam(required = false) String sortBy,
        @RequestParam(required = false) String sortDir,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "50") int size
    ) {
        // "project" may be repeated; a single one is the case the service scopes and authorizes by
        Long projectId = projectIds != null && projectIds.size() == 1 ? projectIds.get(0) : null;
        // aql present -> discrete filter params (including q) ignored, same coexistence rule as Detection's.
        if (aql != null && !aql.isBlank()) {
            return PagedResponse.of(service.listByAql(projectId, organizationId, includeDrafts, aql, sortBy, sortDir, page, size), f -> f);
        }
        return PagedResponse.of(service.list(projectId, projectIds, organizationId, includeDrafts, severity, statusId, iterationLabel, q, page, size), f -> f);
    }

    @Operation(summary = "List by asset (finding)", operationId = "listByAssetFinding")
    @GetMapping("/findings/by-asset")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public List<FindingDto> listByAsset(
        @QueryRef(value = QueryRef.Kind.ASSET, required = true) Long assetId,
        @QueryRef(QueryRef.Kind.PROJECT) Long projectId,
        @QueryRef(QueryRef.Kind.ORGANIZATION) Long organizationId
    ) {
        return service.listByAsset(assetId, projectId, organizationId);
    }

    @Operation(summary = "Get finding", operationId = "getFinding")
    @GetMapping("/organizations/{orgSlug}/projects/{projectRef}/findings/{findingRef}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public FindingDto get(@FindingRef Long id) {
        return service.get(id);
    }

    @Operation(summary = "Create finding", operationId = "createFinding")
    @PostMapping("/findings")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ResponseEntity<FindingDto> create(@Valid @RequestBody CreateFindingRequest req) {
        FindingDto created = service.create(req);
        return ResponseEntity.created(URI.create("/api/v1/findings/" + created.id())).body(created);
    }

    @Operation(summary = "Update finding", operationId = "updateFinding")
    @PatchMapping("/organizations/{orgSlug}/projects/{projectRef}/findings/{findingRef}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public FindingDto update(@FindingRef Long id, @ProjectRef Long projectId,
                             @Valid @RequestBody UpdateFindingRequest req) {
        return service.update(id, projectId, req);
    }

    @Operation(summary = "Delete finding", operationId = "deleteFinding")
    @DeleteMapping("/organizations/{orgSlug}/projects/{projectRef}/findings/{findingRef}")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<Void> delete(@FindingRef Long id, @ProjectRef Long projectId) {
        service.delete(id, projectId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Add affection", operationId = "addAffection")
    @PostMapping("/organizations/{orgSlug}/projects/{projectRef}/findings/{findingRef}/affections")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public FindingDto addAffection(@FindingRef Long id, @ProjectRef Long projectId,
                                   @Valid @RequestBody CreateFindingRequest.AffectionRequest req) {
        return service.addAffection(id, projectId, req);
    }

    @Operation(summary = "Publish (finding)", operationId = "publishFinding")
    @PostMapping("/organizations/{orgSlug}/projects/{projectRef}/findings/{findingRef}/publish")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public FindingDto publish(@FindingRef Long id, @ProjectRef Long projectId) {
        return service.publish(id, projectId);
    }

    /** Moves an already-published finding to a different iteration in a MONITOR project — see
     *  {@link FindingService#moveIteration} for why this exists and what it changes. */
    @Operation(summary = "Move iteration", operationId = "moveIteration")
    @PostMapping("/organizations/{orgSlug}/projects/{projectRef}/findings/{findingRef}/move-iteration")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public FindingDto moveIteration(@FindingRef Long id, @ProjectRef Long projectId,
                                     @Valid @RequestBody MoveIterationRequest req) {
        return service.moveIteration(id, projectId, req.iterationLabel());
    }

    @Operation(summary = "Publish batch", operationId = "publishBatch")
    @PostMapping("/findings/publish-batch")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<FindingDto> publishBatch(@QueryRef(value = QueryRef.Kind.PROJECT, required = true) Long projectId,
                                         @Valid @RequestBody PublishBatchRequest req) {
        return service.publishBatch(projectId, req.ids());
    }

    @Operation(summary = "Publish all ready", operationId = "publishAllReady")
    @PostMapping("/findings/publish-all-ready")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<FindingDto> publishAllReady(@QueryRef(value = QueryRef.Kind.PROJECT, required = true) Long projectId) {
        return service.publishAllReady(projectId);
    }

    /** Manual "Report" button — email this finding directly, no workflow or {@code Report}
     *  entity involved (see {@code FindingEmailReportService#sendEmailForFinding}). Only a
     *  published finding can be reported; the service enforces that. */
    @Operation(summary = "Send email (finding)", operationId = "sendEmailFinding")
    @PostMapping("/organizations/{orgSlug}/projects/{projectRef}/findings/{findingRef}/send-email")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ResponseEntity<Void> sendEmail(@FindingRef Long id, @Valid @RequestBody SendEmailReportRequest req) {
        service.get(id); // access check
        emailReportSvc.sendEmailForFinding(id, req.emailTemplateId(), req.integrationId(), req.to(), req.cc(), req.bcc());
        return ResponseEntity.noContent().build();
    }

    /** "Preview" button in the "Report" dialog — renders the subject/HTML an actual send would
     *  produce, without sending (see {@code FindingEmailReportService#previewForFinding}). */
    @Operation(summary = "Email preview", operationId = "emailPreview")
    @GetMapping("/organizations/{orgSlug}/projects/{projectRef}/findings/{findingRef}/email-preview")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public EmailPreviewDto emailPreview(@FindingRef Long id, @RequestParam Long emailTemplateId) {
        service.get(id); // access check
        return emailReportSvc.previewForFinding(id, emailTemplateId);
    }

    /** Recipients to pre-fill the "Report" dialog's To/CC/BCC with, resolved from this finding's
     *  project's "email_recipients" Rules of Engagement (see {@code ReportRecipientRuleService}).
     *  Purely a suggestion — the operator can add/remove before sending. */
    @Operation(summary = "Suggested recipients", operationId = "suggestedRecipients")
    @GetMapping("/organizations/{orgSlug}/projects/{projectRef}/findings/{findingRef}/suggested-recipients")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public SuggestedRecipientsDto suggestedRecipients(@FindingRef Long id) {
        service.get(id); // access check
        return SuggestedRecipientsDto.from(recipientRuleSvc.resolve(id));
    }

    @Operation(summary = "Save as template", operationId = "saveAsTemplateFinding")
    @PostMapping("/organizations/{orgSlug}/projects/{projectRef}/findings/{findingRef}/save-as-template")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    @org.springframework.web.bind.annotation.ResponseStatus(org.springframework.http.HttpStatus.CREATED)
    public FindingTemplateDto saveAsTemplate(@FindingRef Long id, @ProjectRef Long projectId) {
        return service.saveAsTemplate(id, projectId);
    }

    @Operation(summary = "Mark ready to report", operationId = "markReadyToReport")
    @PostMapping("/organizations/{orgSlug}/projects/{projectRef}/findings/{findingRef}/ready-to-report")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public FindingDto markReadyToReport(@FindingRef Long id, @ProjectRef Long projectId) {
        return service.markReadyToReport(id, projectId, true);
    }

    @Operation(summary = "Unmark ready to report", operationId = "unmarkReadyToReport")
    @DeleteMapping("/organizations/{orgSlug}/projects/{projectRef}/findings/{findingRef}/ready-to-report")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public FindingDto unmarkReadyToReport(@FindingRef Long id, @ProjectRef Long projectId) {
        return service.markReadyToReport(id, projectId, false);
    }

    @Operation(summary = "Update field (finding)", operationId = "updateFieldFinding")
    @PatchMapping("/organizations/{orgSlug}/projects/{projectRef}/findings/{findingRef}/fields/{fieldId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public FindingDto updateField(@FindingRef Long id, @ProjectRef Long projectId, @PathVariable Long fieldId,
                                  @Valid @RequestBody FieldTextRequest body) {
        return service.updateField(id, projectId, fieldId, body.fieldText());
    }

    @Operation(summary = "Add field (finding)", operationId = "addFieldFinding")
    @PostMapping("/organizations/{orgSlug}/projects/{projectRef}/findings/{findingRef}/fields")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public FindingDto addField(@FindingRef Long id, @ProjectRef Long projectId,
                               @Valid @RequestBody NewFieldRequest body) {
        return service.addField(id, projectId, body.typeId(), body.fieldText());
    }

    @Operation(summary = "Remove field (finding)", operationId = "removeFieldFinding")
    @DeleteMapping("/organizations/{orgSlug}/projects/{projectRef}/findings/{findingRef}/fields/{fieldId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public FindingDto removeField(@FindingRef Long id, @ProjectRef Long projectId, @PathVariable Long fieldId) {
        return service.removeField(id, projectId, fieldId);
    }

    @Operation(summary = "Add score (finding)", operationId = "addScoreFinding")
    @PostMapping("/organizations/{orgSlug}/projects/{projectRef}/findings/{findingRef}/scores")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public FindingDto addScore(@FindingRef Long id, @ProjectRef Long projectId,
                               @Valid @RequestBody NewScoreRequest body) {
        return service.addScore(id, projectId, body.typeId(), body.score(), body.vector(),
            Boolean.TRUE.equals(body.isDefault()), body.comment(), body.ssvcLeafNodeId());
    }

    @Operation(summary = "Update score (finding)", operationId = "updateScoreFinding")
    @PatchMapping("/organizations/{orgSlug}/projects/{projectRef}/findings/{findingRef}/scores/{scoreId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public FindingDto updateScore(@FindingRef Long id, @ProjectRef Long projectId, @PathVariable Long scoreId,
                                  @Valid @RequestBody ScoreUpdateRequest body) {
        var leaf = body.ssvcLeafNodeId();
        return service.updateScore(id, projectId, scoreId, body.score(), body.vector(), body.isDefault(), body.comment(),
            leaf == null || leaf.isNull() ? null : leaf.asLong(), leaf != null);
    }

    @Operation(summary = "Remove score (finding)", operationId = "removeScoreFinding")
    @DeleteMapping("/organizations/{orgSlug}/projects/{projectRef}/findings/{findingRef}/scores/{scoreId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public FindingDto removeScore(@FindingRef Long id, @ProjectRef Long projectId, @PathVariable Long scoreId) {
        return service.removeScore(id, projectId, scoreId);
    }

    @Operation(summary = "Add reference", operationId = "addReference")
    @PostMapping("/organizations/{orgSlug}/projects/{projectRef}/findings/{findingRef}/references/{referenceId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public FindingDto addReference(@FindingRef Long id, @ProjectRef Long projectId, @PathVariable Long referenceId) {
        return service.addReference(id, projectId, referenceId);
    }

    @Operation(summary = "Remove reference", operationId = "removeReference")
    @DeleteMapping("/organizations/{orgSlug}/projects/{projectRef}/findings/{findingRef}/references/{referenceId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public FindingDto removeReference(@FindingRef Long id, @ProjectRef Long projectId, @PathVariable Long referenceId) {
        return service.removeReference(id, projectId, referenceId);
    }

    @Operation(summary = "Assign tag (finding)", operationId = "assignTagFinding")
    @PostMapping("/organizations/{orgSlug}/projects/{projectRef}/findings/{findingRef}/tags/{tagId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public FindingDto assignTag(@FindingRef Long id, @ProjectRef Long projectId, @PathVariable Long tagId) {
        return service.assignTag(id, projectId, tagId);
    }

    @Operation(summary = "Unassign tag (finding)", operationId = "unassignTagFinding")
    @DeleteMapping("/organizations/{orgSlug}/projects/{projectRef}/findings/{findingRef}/tags/{tagId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public FindingDto unassignTag(@FindingRef Long id, @ProjectRef Long projectId, @PathVariable Long tagId) {
        return service.unassignTag(id, projectId, tagId);
    }
}
