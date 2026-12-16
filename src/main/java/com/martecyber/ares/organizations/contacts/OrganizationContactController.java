package com.martecyber.ares.organizations.contacts;

import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import com.martecyber.ares.common.web.OrgRef;
import com.martecyber.ares.organizations.contacts.dto.CreateOrganizationContactRequest;
import com.martecyber.ares.organizations.contacts.dto.OrganizationContactDto;
import com.martecyber.ares.organizations.contacts.dto.UpdateOrganizationContactRequest;
import com.martecyber.ares.users.OrgScopeService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Reusable named email contacts per organization (e.g. "Ticketing") — referenced by
 *  "email_recipients" Rules of Engagement to auto-populate a finding report's To/CC/BCC. */
@Tag(name = "Organizations")
@RestController
@RequestMapping("/api/v1/organizations/{orgSlug}/contacts")
@PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
public class OrganizationContactController {

    private final OrganizationContactService service;
    private final OrgScopeService orgScope;

    public OrganizationContactController(OrganizationContactService service, OrgScopeService orgScope) {
        this.service = service;
        this.orgScope = orgScope;
    }

    @Operation(operationId = "listOrganizationContacts", summary = "List email contacts")
    @GetMapping
    public List<OrganizationContactDto> list(@OrgRef Long orgId, Authentication auth) {
        orgScope.assertOrgAccess(auth, orgId);
        return service.list(orgId);
    }

    @Operation(operationId = "createOrganizationContact", summary = "Add an email contact")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrganizationContactDto create(@OrgRef Long orgId, @Valid @RequestBody CreateOrganizationContactRequest req,
                                          Authentication auth) {
        orgScope.assertOrgAccess(auth, orgId);
        return service.create(orgId, req);
    }

    @Operation(operationId = "updateOrganizationContact", summary = "Update an email contact")
    @PatchMapping("/{contactId}")
    public OrganizationContactDto update(@OrgRef Long orgId, @PathVariable Long contactId,
                                          @Valid @RequestBody UpdateOrganizationContactRequest req, Authentication auth) {
        orgScope.assertOrgAccess(auth, orgId);
        return service.update(orgId, contactId, req);
    }

    @Operation(operationId = "deleteOrganizationContact", summary = "Delete an email contact")
    @DeleteMapping("/{contactId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@OrgRef Long orgId, @PathVariable Long contactId, Authentication auth) {
        orgScope.assertOrgAccess(auth, orgId);
        service.delete(orgId, contactId);
    }
}
