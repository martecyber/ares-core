package com.martecyber.ares.reporting;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.martecyber.ares.common.web.QueryRef;
import com.martecyber.ares.common.PagedResponse;
import com.martecyber.ares.reporting.dto.*;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.Map;

@Tag(name = "Reports")
@RestController
public class ReportController {

    private final ReportService svc;
    private final ReportTemplateService templateSvc;
    private final ReportGenerationService generationSvc;
    private final ReportFieldTypeService fieldTypeSvc;
    private final FindingEmailReportService emailReportSvc;

    private final com.martecyber.ares.users.OrgScopeService orgScope;

    public ReportController(ReportService svc, ReportTemplateService templateSvc,
                             ReportGenerationService generationSvc,
                             ReportFieldTypeService fieldTypeSvc,
                             FindingEmailReportService emailReportSvc,
                            com.martecyber.ares.users.OrgScopeService orgScope) {
        this.orgScope = orgScope;
        this.svc = svc;
        this.templateSvc = templateSvc;
        this.generationSvc = generationSvc;
        this.fieldTypeSvc = fieldTypeSvc;
        this.emailReportSvc = emailReportSvc;
    }

    // ── Reports ────────────────────────────────────────────────────────────────

    @Operation(summary = "List reports", operationId = "listReports")
    @GetMapping("/api/v1/reports")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public PagedResponse<ReportDto> list(
        @QueryRef(QueryRef.Kind.ORGANIZATION) Long organizationId,
        @QueryRef(QueryRef.Kind.PROJECT) Long projectId,
        @RequestParam(required = false) String status,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "50") int size
    ) {
        return PagedResponse.of(svc.list(organizationId, projectId, status, page, size));
    }

    @Operation(summary = "Get report", operationId = "getReport")
    @GetMapping("/api/v1/reports/{reportId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public ReportDto get(@PathVariable("reportId") Long id) { return svc.get(id); }

    @Operation(summary = "Create report", operationId = "createReport")
    @PostMapping("/api/v1/reports")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ReportDto create(@Valid @RequestBody GenerateReportRequest req) {
        orgScope.assertCurrentProjectAccess(req.projectId());
        return generationSvc.create(req);
    }

    @Operation(summary = "Generate legacy", operationId = "generateLegacy")
    @PostMapping("/api/v1/reports/generate")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ReportDto generateLegacy(@Valid @RequestBody GenerateReportRequest req) {
        orgScope.assertCurrentProjectAccess(req.projectId());
        return generationSvc.create(req);
    }

    @Operation(summary = "Generate document", operationId = "generateDocument")
    @PostMapping("/api/v1/reports/{reportId}/generate-document")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ReportDto generateDocument(@PathVariable("reportId") Long id,
                                       @Valid @RequestBody(required = false) GenerateDocumentRequest body) {
        Long templateId = body == null ? null : body.templateId();
        svc.get(id); // access check
        return generationSvc.generateDocument(id, templateId);
    }

    /** Alternative to {@code generate-document} — emails the already-created report (via a KB
     *  {@code EmailTemplate}) instead of rendering a DOCX. Only valid for a single-finding report. */
    @Operation(summary = "Send email (report)", operationId = "sendEmailReport")
    @PostMapping("/api/v1/reports/{reportId}/send-email")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ResponseEntity<Void> sendEmail(@PathVariable("reportId") Long id, @Valid @RequestBody SendEmailReportRequest req) {
        svc.get(id); // access check
        emailReportSvc.sendEmail(id, req.emailTemplateId(), req.integrationId(), req.to(), req.cc(), req.bcc());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Preview (report)", operationId = "previewReport")
    @GetMapping("/api/v1/reports/{reportId}/preview")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public Map<String, Object> preview(@PathVariable("reportId") Long id) {
        svc.get(id); // access check + client-published filter
        return generationSvc.buildPreviewData(id);
    }

    @Operation(summary = "Export json (report)", operationId = "exportJsonReport")
    @GetMapping("/api/v1/reports/{reportId}/export-json")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ResponseEntity<java.util.Map<String, Object>> exportJson(@PathVariable("reportId") Long id) {
        svc.get(id); // access check
        java.util.Map<String, Object> data = generationSvc.exportJson(id);
        String filename = "report_" + id + ".json";
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
            .contentType(MediaType.APPLICATION_JSON)
            .body(data);
    }

    @Operation(summary = "Publish (report)", operationId = "publishReport")
    @PostMapping("/api/v1/reports/{reportId}/publish")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ReportDto publish(@PathVariable("reportId") Long id) { return svc.publish(id); }

    @Operation(summary = "Upload document", operationId = "uploadDocument")
    @PostMapping("/api/v1/reports/{reportId}/documents")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ReportDto uploadDocument(@PathVariable("reportId") Long id,
                                     @RequestParam("file") MultipartFile file) throws IOException {
        return svc.uploadDocument(id, file);
    }

    @Operation(summary = "Download (report)", operationId = "downloadReport")
    @GetMapping("/api/v1/reports/{reportId}/download")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public ResponseEntity<byte[]> download(@PathVariable("reportId") Long id) {
        byte[] bytes = svc.download(id);
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"report_" + id + ".docx\"")
            .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.wordprocessingml.document"))
            .body(bytes);
    }

    @Operation(summary = "Delete report", operationId = "deleteReport")
    @DeleteMapping("/api/v1/reports/{reportId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public void delete(@PathVariable("reportId") Long id) { svc.delete(id); }

    // ── Report templates ───────────────────────────────────────────────────────

    @Operation(summary = "List templates", operationId = "listTemplatesReport")
    @GetMapping("/api/v1/report-templates")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<ReportTemplateDto> listTemplates(
        @RequestParam(required = false) Long projectTypeId
    ) {
        if (projectTypeId != null) return templateSvc.listForProjectType(projectTypeId);
        return templateSvc.listAll();
    }

    @Operation(summary = "Get template (report)", operationId = "getTemplateReport")
    @GetMapping("/api/v1/report-templates/{reportTemplateId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ReportTemplateDto getTemplate(@PathVariable("reportTemplateId") Long id) { return templateSvc.get(id); }

    @Operation(summary = "Upload template", operationId = "uploadTemplate")
    @PostMapping("/api/v1/report-templates")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<ReportTemplateDto> uploadTemplate(
        @RequestParam("file") MultipartFile file,
        @RequestParam("name") String name,
        @RequestParam(value = "description", required = false, defaultValue = "") String description,
        @RequestParam(value = "isGeneric", required = false, defaultValue = "false") boolean isGeneric
    ) throws IOException {
        ReportTemplateDto created = templateSvc.upload(file, name, description, isGeneric);
        return ResponseEntity.created(URI.create("/api/v1/report-templates/" + created.id())).body(created);
    }

    @Operation(summary = "Update template", operationId = "updateTemplate")
    @PatchMapping("/api/v1/report-templates/{reportTemplateId}")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ReportTemplateDto updateTemplate(@PathVariable("reportTemplateId") Long id,
                                             @Valid @RequestBody UpdateReportTemplateRequest req) {
        return templateSvc.update(id, req);
    }

    @Operation(summary = "Update template file", operationId = "updateTemplateFile")
    @PostMapping("/api/v1/report-templates/{reportTemplateId}/file")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ReportTemplateDto updateTemplateFile(@PathVariable("reportTemplateId") Long id,
                                                @RequestParam("file") MultipartFile file) throws IOException {
        return templateSvc.updateFile(id, file);
    }

    @Operation(summary = "Delete template", operationId = "deleteTemplate")
    @DeleteMapping("/api/v1/report-templates/{reportTemplateId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public void deleteTemplate(@PathVariable("reportTemplateId") Long id) { templateSvc.delete(id); }

    @Operation(summary = "Download template", operationId = "downloadTemplate")
    @GetMapping("/api/v1/report-templates/{reportTemplateId}/download")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ResponseEntity<byte[]> downloadTemplate(@PathVariable("reportTemplateId") Long id) {
        byte[] bytes = templateSvc.downloadTemplate(id);
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"template_" + id + ".docx\"")
            .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.wordprocessingml.document"))
            .body(bytes);
    }

    @Operation(summary = "Analyze template", operationId = "analyzeTemplate")
    @GetMapping("/api/v1/report-templates/{reportTemplateId}/analyze")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<TemplateVariableResponse> analyzeTemplate(@PathVariable("reportTemplateId") Long id) throws Exception {
        return generationSvc.analyzeTemplate(id);
    }

    // ── Report field types (admin) ─────────────────────────────────────────────

    @Operation(summary = "List field types", operationId = "listFieldTypesReport")
    @GetMapping("/api/v1/report-field-types")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<ReportFieldTypeDto> listFieldTypes() { return fieldTypeSvc.listAll(); }

    @Operation(summary = "Get field type", operationId = "getFieldType")
    @GetMapping("/api/v1/report-field-types/{reportFieldTypeId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ReportFieldTypeDto getFieldType(@PathVariable("reportFieldTypeId") Long id) { return fieldTypeSvc.get(id); }

    @Operation(summary = "Create field type", operationId = "createFieldTypeReport")
    @PostMapping("/api/v1/report-field-types")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<ReportFieldTypeDto> createFieldType(@Valid @RequestBody NewReportFieldTypeRequest body) {
        ReportFieldTypeDto created = fieldTypeSvc.create(body);
        return ResponseEntity.created(URI.create("/api/v1/report-field-types/" + created.id())).body(created);
    }

    @Operation(summary = "Update field type", operationId = "updateFieldTypeReport")
    @PatchMapping("/api/v1/report-field-types/{reportFieldTypeId}")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ReportFieldTypeDto updateFieldType(@PathVariable("reportFieldTypeId") Long id, @Valid @RequestBody ReportFieldTypeUpdateRequest body) {
        return fieldTypeSvc.update(id, body);
    }

    @Operation(summary = "Delete field type", operationId = "deleteFieldTypeReport")
    @DeleteMapping("/api/v1/report-field-types/{reportFieldTypeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public void deleteFieldType(@PathVariable("reportFieldTypeId") Long id) { fieldTypeSvc.delete(id); }

    // ── Report field templates (admin sub-resource) ────────────────────────────

    @Operation(summary = "Create field template", operationId = "createFieldTemplate")
    @PostMapping("/api/v1/report-field-types/{typeId}/templates")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    @org.springframework.web.bind.annotation.ResponseStatus(org.springframework.http.HttpStatus.CREATED)
    public ReportFieldTypeDto.FieldTemplateDto createFieldTemplate(
        @PathVariable Long typeId, @Valid @RequestBody NewFieldTemplateRequest body) {
        return fieldTypeSvc.createTemplate(typeId, body);
    }

    @Operation(summary = "Update field template", operationId = "updateFieldTemplate")
    @PatchMapping("/api/v1/report-field-types/{typeId}/templates/{tplId}")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ReportFieldTypeDto.FieldTemplateDto updateFieldTemplate(
        @PathVariable Long typeId, @PathVariable Long tplId, @Valid @RequestBody FieldTemplateUpdateRequest body) {
        return fieldTypeSvc.updateTemplate(typeId, tplId, body);
    }

    @Operation(summary = "Delete field template", operationId = "deleteFieldTemplate")
    @DeleteMapping("/api/v1/report-field-types/{typeId}/templates/{tplId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public void deleteFieldTemplate(@PathVariable Long typeId, @PathVariable Long tplId) {
        fieldTypeSvc.deleteTemplate(typeId, tplId);
    }
}
