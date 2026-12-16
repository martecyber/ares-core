package com.martecyber.ares.integrations.notifications;

import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import com.martecyber.ares.integrations.notifications.dto.MessagingDtos.*;

import java.util.List;

/** Admin CRUD for messaging integrations + a "Test" endpoint to verify config. */
@Tag(name = "Integrations")
@RestController
@RequestMapping("/api/v1/messaging-integrations")
public class MessagingIntegrationController {

    private final MessagingService service;

    public MessagingIntegrationController(MessagingService service) { this.service = service; }

    @Operation(summary = "List messaging integrations", operationId = "listMessagingIntegrations")
    @GetMapping
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<IntegrationDto> list() { return service.list(); }

    @Operation(summary = "Get messaging integration", operationId = "getMessagingIntegration")
    @GetMapping("/{messagingIntegrationId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public IntegrationDto get(@PathVariable("messagingIntegrationId") Long id) { return service.get(id); }

    @Operation(summary = "Create messaging integration", operationId = "createMessagingIntegration")
    @PostMapping
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<IntegrationDto> create(@Valid @RequestBody CreateIntegrationRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(req));
    }

    @Operation(summary = "Update messaging integration", operationId = "updateMessagingIntegration")
    @PatchMapping("/{messagingIntegrationId}")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public IntegrationDto update(@PathVariable("messagingIntegrationId") Long id, @Valid @RequestBody UpdateIntegrationRequest req) {
        return service.update(id, req);
    }

    @Operation(summary = "Delete messaging integration", operationId = "deleteMessagingIntegration")
    @DeleteMapping("/{messagingIntegrationId}")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable("messagingIntegrationId") Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Test (messaging integration)", operationId = "testMessagingIntegration")
    @PostMapping("/{messagingIntegrationId}/test")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<Void> test(@PathVariable("messagingIntegrationId") Long id, @Valid @RequestBody(required = false) TestRequest req) {
        service.sendTest(id, req);
        return ResponseEntity.noContent().build();
    }

    // ── Grants ────────────────────────────────────────────────────

    @Operation(summary = "List grants (messaging integration)", operationId = "listGrantsMessagingIntegration")
    @GetMapping("/{messagingIntegrationId}/grants")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<GrantDto> listGrants(@PathVariable("messagingIntegrationId") Long id) {
        return service.listGrants(id);
    }

    @Operation(summary = "Create grant (messaging integration)", operationId = "createGrantMessagingIntegration")
    @PostMapping("/{messagingIntegrationId}/grants")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<GrantDto> createGrant(@PathVariable("messagingIntegrationId") Long id,
                                                  @Valid @RequestBody CreateGrantRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createGrant(id, req));
    }

    @Operation(summary = "Revoke grant (messaging integration)", operationId = "revokeGrantMessagingIntegration")
    @DeleteMapping("/{messagingIntegrationId}/grants/{grantId}")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<Void> revokeGrant(@PathVariable("messagingIntegrationId") Long id, @PathVariable Long grantId) {
        service.revokeGrant(grantId);
        return ResponseEntity.noContent().build();
    }
}
