package com.martecyber.ares.users;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.martecyber.ares.users.dto.CreateRoleRequest;
import com.martecyber.ares.users.dto.RoleDto;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@Tag(name = "Users and access")
@RestController
@RequestMapping("/api/v1/roles")
@PreAuthorize("hasRole('MSSP_ADMIN')")
public class RoleController {

    private final RoleService svc;

    public RoleController(RoleService svc) { this.svc = svc; }

    @Operation(summary = "List roles", operationId = "listRoles")
    @GetMapping
    public List<RoleDto> list() { return svc.list(); }

    @Operation(summary = "Get role", operationId = "getRole")
    @GetMapping("/{roleId}")
    public RoleDto get(@PathVariable("roleId") Long id) { return svc.get(id); }

    @Operation(summary = "Create role", operationId = "createRole")
    @PostMapping
    public ResponseEntity<RoleDto> create(@Valid @RequestBody CreateRoleRequest req) {
        RoleDto created = svc.create(req);
        return ResponseEntity.created(URI.create("/api/v1/roles/" + created.id())).body(created);
    }

    @Operation(summary = "Delete role", operationId = "deleteRole")
    @DeleteMapping("/{roleId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable("roleId") Long id) { svc.delete(id); }

    @Operation(summary = "Add permission", operationId = "addPermission")
    @PostMapping("/{roleId}/permissions/{permissionId}")
    public RoleDto addPermission(@PathVariable("roleId") Long id, @PathVariable Long permissionId) {
        return svc.addPermission(id, permissionId);
    }

    @Operation(summary = "Remove permission", operationId = "removePermission")
    @DeleteMapping("/{roleId}/permissions/{permissionId}")
    public RoleDto removePermission(@PathVariable("roleId") Long id, @PathVariable Long permissionId) {
        return svc.removePermission(id, permissionId);
    }
}
