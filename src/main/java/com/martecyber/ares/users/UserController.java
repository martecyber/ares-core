package com.martecyber.ares.users;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.martecyber.ares.common.web.QueryRef;
import com.martecyber.ares.common.PagedResponse;
import com.martecyber.ares.users.dto.CreateUserRequest;
import com.martecyber.ares.users.dto.ResetPasswordRequest;
import com.martecyber.ares.users.dto.UpdateUserRequest;
import com.martecyber.ares.users.dto.UserSummaryDto;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@Tag(name = "Users and access")
@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserService service;

    public UserController(UserService service) {
        this.service = service;
    }

    @Operation(summary = "List users", operationId = "listUsers")
    @GetMapping
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public PagedResponse<UserSummaryDto> list(
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "50") int size
    ) {
        return PagedResponse.of(service.list(page, size), u -> u);
    }

    @Operation(summary = "Get user", operationId = "getUser")
    @GetMapping("/{userId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public UserSummaryDto get(@PathVariable("userId") Long id) {
        return service.get(id);
    }

    @Operation(summary = "Create user", operationId = "createUser")
    @PostMapping
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<UserSummaryDto> create(@Valid @RequestBody CreateUserRequest req) {
        UserSummaryDto created = service.create(req);
        return ResponseEntity.created(URI.create("/api/v1/users/" + created.id())).body(created);
    }

    @Operation(summary = "Update user", operationId = "updateUser")
    @PatchMapping("/{userId}")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public UserSummaryDto update(@PathVariable("userId") Long id, @Valid @RequestBody UpdateUserRequest req) {
        return service.update(id, req);
    }

    @Operation(summary = "Reset password", operationId = "resetPassword")
    @PostMapping("/{userId}/reset-password")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<Void> resetPassword(@PathVariable("userId") Long id, @Valid @RequestBody ResetPasswordRequest req) {
        service.resetPassword(id, req);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Delete user", operationId = "deleteUser")
    @DeleteMapping("/{userId}")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable("userId") Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Hard delete (user)", operationId = "hardDeleteUser")
    @DeleteMapping("/{userId}/permanent")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<Void> hardDelete(@PathVariable("userId") Long id) {
        service.hardDelete(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Assign role (user)", operationId = "assignRoleUser")
    @PostMapping("/{userId}/roles")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public UserSummaryDto assignRole(
        @PathVariable("userId") Long id,
        @RequestParam Long roleId,
        @QueryRef(value = QueryRef.Kind.ORGANIZATION) Long organizationId
    ) {
        // No organization code = platform-wide role (stored as organization 0).
        return service.assignRole(id, roleId, organizationId == null ? 0L : organizationId);
    }

    @Operation(summary = "Remove role (user)", operationId = "removeRoleUser")
    @DeleteMapping("/{userId}/roles/{roleId}")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<Void> removeRole(
        @PathVariable("userId") Long id,
        @PathVariable Long roleId,
        @QueryRef(value = QueryRef.Kind.ORGANIZATION) Long organizationId
    ) {
        service.removeRole(id, roleId, organizationId == null ? 0L : organizationId);
        return ResponseEntity.noContent().build();
    }

    /**
     * Assigns (or clears, with `calendarId: null`) the user's holiday calendar.
     * Dedicated endpoint to keep PATCH semantics clean — `null` here means "clear",
     * distinct from "field missing" which PATCH would treat as "no change".
     */
    @Operation(summary = "Set holiday calendar", operationId = "setHolidayCalendar")
    @PutMapping("/{userId}/holiday-calendar")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public UserSummaryDto setHolidayCalendar(@PathVariable("userId") Long id,
                                              @Valid @RequestBody HolidayAssignRequest req) {
        return service.setHolidayCalendar(id, req == null ? null : req.calendarId());
    }

    public record HolidayAssignRequest(Long calendarId) {}
}
