package com.martecyber.ares.organizations;

import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import com.martecyber.ares.common.web.OrgRef;
import com.martecyber.ares.common.PagedResponse;
import com.martecyber.ares.organizations.dto.AddOperatorRequest;
import com.martecyber.ares.organizations.dto.OperatorDto;
import com.martecyber.ares.organizations.dto.OrgRoleDto;
import com.martecyber.ares.organizations.dto.CreateOrganizationRequest;
import com.martecyber.ares.organizations.dto.OrgDashboardDto;
import com.martecyber.ares.organizations.dto.OrganizationDto;
import com.martecyber.ares.organizations.dto.UpdateOrganizationRequest;
import com.martecyber.ares.users.OrgScopeService;
import com.martecyber.ares.users.RoleRepository;
import com.martecyber.ares.users.UserRepository;
import com.martecyber.ares.users.UserRoleId;
import com.martecyber.ares.users.UserRoleRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URI;

@Tag(name = "Organizations")
@RestController
@RequestMapping("/api/v1/organizations")
public class OrganizationController {

    private final OrganizationService service;
    private final UserRoleRepository userRoleRepo;
    private final UserRepository userRepo;
    private final RoleRepository roleRepo;
    private final OrgScopeService orgScope;

    public OrganizationController(OrganizationService service, UserRoleRepository userRoleRepo,
                                   UserRepository userRepo, RoleRepository roleRepo, OrgScopeService orgScope) {
        this.service = service;
        this.userRoleRepo = userRoleRepo;
        this.userRepo = userRepo;
        this.roleRepo = roleRepo;
        this.orgScope = orgScope;
    }

    @Operation(operationId = "listOrganizations", summary = "List organizations")
    @GetMapping
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public PagedResponse<OrganizationDto> list(
        @RequestParam(required = false) String status,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "50") int size,
        Authentication auth
    ) {
        boolean isAdmin = auth.getAuthorities().stream()
            .anyMatch(a -> "ROLE_MSSP_ADMIN".equals(a.getAuthority()));
        Long userId = isAdmin ? null : Long.parseLong(auth.getName());
        return PagedResponse.of(service.list(status, page, size, userId), o -> o);
    }

    @Operation(operationId = "getOrganization", summary = "Get an organization")
    @GetMapping("/{orgSlug}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public OrganizationDto get(@OrgRef Long id, Authentication auth) {
        orgScope.assertOrgAccess(auth, id);
        return service.get(id);
    }

    @Operation(operationId = "getOrganizationDashboard", summary = "Get the organization dashboard")
    @GetMapping("/{orgSlug}/dashboard")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public OrgDashboardDto dashboard(@OrgRef Long id, Authentication auth) {
        orgScope.assertOrgAccess(auth, id);
        return service.getDashboard(id);
    }

    /**
     * Returns the current user's role in the given organization, or an empty string if none.
     * MSSP_ADMINs always have implicit access (handled client-side).
     */
    @Operation(operationId = "getMyOrganizationRole", summary = "Get my role in the organization")
    @GetMapping("/{orgSlug}/my-role")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
    public OrgRoleDto myOrgRole(@OrgRef Long id, Authentication auth) {
        Long userId = Long.parseLong(auth.getName());
        return new OrgRoleDto(userRoleRepo.findByUserIdAndOrganizationId(userId, id).stream()
            .map(ur -> ur.getRole() != null ? ur.getRole().getCode() : null)
            .filter(java.util.Objects::nonNull)
            .findFirst()
            .orElse(""));
    }

    /** List operators assigned to this organization. */
    @Operation(operationId = "listOrganizationOperators", summary = "List the users assigned to the organization")
    @GetMapping("/{orgSlug}/operators")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public java.util.List<OperatorDto> listOperators(@OrgRef Long id) {
        orgScope.assertCurrentOrgAccess(id);
        return userRoleRepo.findByOrganizationId(id).stream()
            .map(ur -> {
                var user = userRepo.findById(ur.getUserId()).orElse(null);
                var role = ur.getRole();
                return new OperatorDto(ur.getUserId(), ur.getRoleId(),
                    role != null ? role.getCode() : "",
                    role != null ? role.getName() : "",
                    user != null ? user.getEmail() : "",
                    user != null && user.getDisplayName() != null ? user.getDisplayName() : "");
            })
            .toList();
    }

    /** Assign an operator role to a user for this organization. */
    @Operation(operationId = "addOrganizationOperator", summary = "Assign a user to the organization")
    @PostMapping("/{orgSlug}/operators")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public void addOperator(@OrgRef Long id, @Valid @RequestBody AddOperatorRequest body) {
        Long userId = body.userId();
        String roleCode = body.roleCode() != null ? body.roleCode() : "MSSP_OPERATOR";
        com.martecyber.ares.users.Role role = roleRepo.findByCode(roleCode)
            .orElseThrow(() -> new IllegalArgumentException("Role not found: " + roleCode));
        userRepo.findById(userId).orElseThrow(() ->
            com.martecyber.ares.common.NotFoundException.of("user", userId));
        var key = new UserRoleId(userId, role.getId(), id);
        if (!userRoleRepo.existsById(key)) {
            var ur = new com.martecyber.ares.users.UserRole();
            ur.setUserId(userId);
            ur.setRoleId(role.getId());
            ur.setOrganizationId(id);
            userRoleRepo.save(ur);
        }
    }

    /** Remove an operator's role from this organization. */
    @Operation(operationId = "removeOrganizationOperator", summary = "Remove a user from the organization")
    @DeleteMapping("/{orgSlug}/operators/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public void removeOperator(@OrgRef Long id, @PathVariable Long userId,
                               @RequestParam(defaultValue = "MSSP_OPERATOR") String roleCode) {
        com.martecyber.ares.users.Role role = roleRepo.findByCode(roleCode)
            .orElseThrow(() -> new IllegalArgumentException("Role not found: " + roleCode));
        userRoleRepo.deleteByUserIdAndRoleIdAndOrganizationId(userId, role.getId(), id);
    }

    @Operation(operationId = "createOrganization", summary = "Create an organization")
    @PostMapping
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<OrganizationDto> create(@Valid @RequestBody CreateOrganizationRequest req) {
        OrganizationDto created = service.create(req);
        return ResponseEntity.created(URI.create("/api/v1/organizations/" + created.slug())).body(created);
    }

    /**
     * MSSP_ADMIN can update anything (including status — archiving). CLIENT_ADMIN can only
     * touch their own organization's name/SLA — {@link OrganizationService#updateProfile}
     * silently ignores status/settings even if supplied, so archiving is impossible either way.
     */
    @Operation(operationId = "updateOrganization", summary = "Update an organization")
    @PatchMapping("/{orgSlug}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','CLIENT_ADMIN')")
    public OrganizationDto update(@OrgRef Long id, @Valid @RequestBody UpdateOrganizationRequest req, Authentication auth) {
        if (orgScope.isPlatformAdmin(auth)) {
            return service.update(id, req);
        }
        orgScope.assertOrgAccess(auth, id);
        return service.updateProfile(id, req);
    }

    @Operation(operationId = "archiveOrganization", summary = "Archive an organization")
    @DeleteMapping("/{orgSlug}")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<Void> archive(@OrgRef Long id) {
        service.archive(id);
        return ResponseEntity.noContent().build();
    }

    /** Irreversible hard delete (unlike {@link #archive}); {@code confirmName} must equal the org's name. */
    @Operation(operationId = "deleteOrganizationPermanently", summary = "Delete an organization and all its data")
    @DeleteMapping("/{orgSlug}/permanent")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<Void> deletePermanently(@OrgRef Long id, @RequestParam String confirmName) {
        service.deletePermanently(id, confirmName);
        return ResponseEntity.noContent().build();
    }

    @Operation(operationId = "uploadOrganizationLogo", summary = "Upload the logo")
    @PostMapping(value = "/{orgSlug}/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','CLIENT_ADMIN')")
    public void uploadLogo(@OrgRef Long id, @RequestParam("file") MultipartFile file, Authentication auth) throws IOException {
        orgScope.assertOrgAccess(auth, id);
        service.uploadLogo(id, file);
    }

    @Operation(operationId = "deleteOrganizationLogo", summary = "Delete the logo")
    @DeleteMapping("/{orgSlug}/logo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','CLIENT_ADMIN')")
    public void deleteLogo(@OrgRef Long id, Authentication auth) {
        orgScope.assertOrgAccess(auth, id);
        service.deleteLogo(id);
    }

    @Operation(operationId = "getOrganizationLogo", summary = "Get the logo")
    @GetMapping("/{orgSlug}/logo")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<byte[]> logo(@OrgRef Long id) {
        OrganizationService.LogoData logo = service.getLogo(id);
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(logo.mime()))
            .header("Cache-Control", "private, max-age=86400")
            .body(logo.data());
    }
}
