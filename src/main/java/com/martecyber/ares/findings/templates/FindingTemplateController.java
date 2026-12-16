package com.martecyber.ares.findings.templates;

import com.martecyber.ares.common.web.QueryRef;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.martecyber.ares.common.PagedResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.net.URI;
import java.util.List;

@Tag(name = "Findings")
@RestController
@RequestMapping("/api/v1/finding-templates")
public class FindingTemplateController {

    private final FindingTemplateService service;

    public FindingTemplateController(FindingTemplateService service) {
        this.service = service;
    }

    @Operation(summary = "List finding templates", operationId = "listFindingTemplates")
    @GetMapping
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public PagedResponse<FindingTemplateDto> list(
        @RequestParam(required = false) String q,
        @RequestParam(required = false) String aql,
        @RequestParam(required = false) String sortBy,
        @RequestParam(required = false) String sortDir,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "50") int size
    ) {
        // aql present -> discrete filter params (including q) ignored, same coexistence rule as Detection's/Finding's.
        if (aql != null && !aql.isBlank()) {
            return PagedResponse.of(service.listByAql(aql, sortBy, sortDir, page, size), t -> t);
        }
        return PagedResponse.of(service.list(q, page, size), t -> t);
    }

    @Operation(summary = "Get finding template", operationId = "getFindingTemplate")
    @GetMapping("/{findingTemplateId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public FindingTemplateDto get(@PathVariable("findingTemplateId") Long id) {
        return service.get(id);
    }

    @Operation(summary = "Create finding template", operationId = "createFindingTemplate")
    @PostMapping
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ResponseEntity<FindingTemplateDto> create(@Valid @RequestBody CreateFindingTemplateRequest req) {
        FindingTemplateDto created = service.create(req);
        return ResponseEntity.created(URI.create("/api/v1/finding-templates/" + created.id())).body(created);
    }

    @Operation(summary = "Update meta (finding template)", operationId = "updateMetaFindingTemplate")
    @PatchMapping("/{findingTemplateId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public FindingTemplateDto updateMeta(@PathVariable("findingTemplateId") Long id,
                                         @Valid @RequestBody TemplateMetaRequest body) {
        return service.updateMeta(id, body.title(), body.severity());
    }

    @Operation(summary = "Update field (finding template)", operationId = "updateFieldFindingTemplate")
    @PatchMapping("/{findingTemplateId}/fields/{fieldId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public FindingTemplateDto updateField(@PathVariable("findingTemplateId") Long id, @PathVariable Long fieldId,
                                          @Valid @RequestBody TemplateFieldTextRequest body) {
        return service.updateField(id, fieldId, body.fieldText() == null ? "" : body.fieldText());
    }

    @Operation(summary = "Add field (finding template)", operationId = "addFieldFindingTemplate")
    @PostMapping("/{findingTemplateId}/fields")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public FindingTemplateDto addField(@PathVariable("findingTemplateId") Long id, @Valid @RequestBody NewTemplateFieldRequest body) {
        return service.addField(id, body.typeId(), body.fieldText());
    }

    @Operation(summary = "Remove field (finding template)", operationId = "removeFieldFindingTemplate")
    @DeleteMapping("/{findingTemplateId}/fields/{fieldId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public FindingTemplateDto removeField(@PathVariable("findingTemplateId") Long id, @PathVariable Long fieldId) {
        return service.removeField(id, fieldId);
    }

    @Operation(summary = "Replace scores", operationId = "replaceScores")
    @PutMapping("/{findingTemplateId}/scores")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public FindingTemplateDto replaceScores(@PathVariable("findingTemplateId") Long id,
                                             @Valid @RequestBody java.util.List<CreateFindingTemplateRequest.ScoreInput> scores) {
        return service.replaceScores(id, scores);
    }

    @Operation(summary = "Replace references", operationId = "replaceReferences")
    @PutMapping("/{findingTemplateId}/references")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public FindingTemplateDto replaceReferences(@PathVariable("findingTemplateId") Long id,
                                                 @Valid @RequestBody java.util.List<Long> referenceIds) {
        return service.replaceReferences(id, referenceIds);
    }

    @Operation(summary = "Assign tag (finding template)", operationId = "assignTagFindingTemplate")
    @PostMapping("/{findingTemplateId}/tags/{tagId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public FindingTemplateDto assignTag(@PathVariable("findingTemplateId") Long id, @PathVariable Long tagId) {
        return service.assignTag(id, tagId);
    }

    @Operation(summary = "Unassign tag (finding template)", operationId = "unassignTagFindingTemplate")
    @DeleteMapping("/{findingTemplateId}/tags/{tagId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public FindingTemplateDto unassignTag(@PathVariable("findingTemplateId") Long id, @PathVariable Long tagId) {
        return service.unassignTag(id, tagId);
    }

    @Operation(summary = "From finding (finding template)", operationId = "fromFindingFindingTemplate")
    @PostMapping("/from-finding/{findingCode}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ResponseEntity<FindingTemplateDto> fromFinding(@QueryRef(value = QueryRef.Kind.FINDING, name = "findingCode", path = true) Long findingId,
                                                           @RequestParam(defaultValue = "false") boolean overwrite,
                                                           @Valid @RequestBody(required = false) FindingTemplateService.FromFindingRequest req) {
        FindingTemplateDto result = service.createFromFinding(findingId, req, overwrite);
        return overwrite
            ? ResponseEntity.ok(result)
            : ResponseEntity.created(URI.create("/api/v1/finding-templates/" + result.id())).body(result);
    }

    @Operation(summary = "Delete finding template", operationId = "deleteFindingTemplate")
    @DeleteMapping("/{findingTemplateId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ResponseEntity<Void> delete(@PathVariable("findingTemplateId") Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Bulk delete (finding template)", operationId = "bulkDeleteFindingTemplate")
    @PostMapping("/bulk-delete")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public BulkDeleteResponse bulkDelete(@Valid @RequestBody List<Long> ids) {
        return new BulkDeleteResponse(service.bulkDelete(ids));
    }

    // ── Export / import ─────────────────────────────────────────────────────────

    @Operation(summary = "Export one (finding template)", operationId = "exportOneFindingTemplate")
    @GetMapping("/{findingTemplateId}/export")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ResponseEntity<CreateFindingTemplateRequest> exportOne(@PathVariable("findingTemplateId") Long id) {
        CreateFindingTemplateRequest data = service.exportOne(id);
        String filename = "finding-template-" + id + ".json";
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
            .contentType(MediaType.APPLICATION_JSON)
            .body(data);
    }

    @Operation(summary = "Export zip (finding template)", operationId = "exportZipFindingTemplate")
    @PostMapping("/export-zip")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ResponseEntity<byte[]> exportZip(@Valid @RequestBody List<Long> ids) {
        byte[] zip = service.exportZip(ids);
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"finding-templates.zip\"")
            .contentType(MediaType.parseMediaType("application/zip"))
            .body(zip);
    }

    @Operation(summary = "Import files (finding template)", operationId = "importFilesFindingTemplate")
    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public FindingTemplateImportResult importFiles(@RequestParam("files") List<MultipartFile> files) {
        return service.importFiles(files);
    }
}
