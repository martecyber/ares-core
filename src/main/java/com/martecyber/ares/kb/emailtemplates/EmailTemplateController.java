package com.martecyber.ares.kb.emailtemplates;

import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.martecyber.ares.common.PagedResponse;
import com.martecyber.ares.kb.emailtemplates.dto.EmailTemplateDto;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

/** KB endpoint for reusable HTML email templates used to deliver a finding as a report by email
 *  (Workflows {@code ACTION_REPORT_FINDING}, email mode). */
@Tag(name = "Knowledge base")
@RestController
@RequestMapping("/api/v1/kb/email-templates")
public class EmailTemplateController {

    private final EmailTemplateService service;

    public EmailTemplateController(EmailTemplateService service) {
        this.service = service;
    }

    @Operation(summary = "List email templates", operationId = "listEmailTemplates")
    @GetMapping
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public PagedResponse<EmailTemplateDto> list(
        @RequestParam(required = false) String q,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "50") int size
    ) {
        return PagedResponse.of(service.list(q, page, size), p -> p);
    }

    @Operation(summary = "Get email template", operationId = "getEmailTemplate")
    @GetMapping("/{emailTemplateId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public EmailTemplateDto get(@PathVariable("emailTemplateId") Long id) {
        return service.get(id);
    }

    @Operation(summary = "Create email template", operationId = "createEmailTemplate")
    @PostMapping
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ResponseEntity<EmailTemplateDto> create(@Valid @RequestBody EmailTemplateService.TemplateRequest req) {
        EmailTemplateDto created = service.create(req);
        return ResponseEntity.status(HttpStatus.CREATED)
            .location(URI.create("/api/v1/kb/email-templates/" + created.id()))
            .body(created);
    }

    @Operation(summary = "Update email template", operationId = "updateEmailTemplate")
    @PutMapping("/{emailTemplateId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public EmailTemplateDto update(@PathVariable("emailTemplateId") Long id, @Valid @RequestBody EmailTemplateService.TemplateRequest req) {
        return service.update(id, req);
    }

    @Operation(summary = "Delete email template", operationId = "deleteEmailTemplate")
    @DeleteMapping("/{emailTemplateId}")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable("emailTemplateId") Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
