package com.martecyber.ares.users;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.martecyber.ares.users.dto.CreatePermissionRequest;
import com.martecyber.ares.users.dto.PermissionDto;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Users and access")
@RestController
@RequestMapping("/api/v1/permissions")
@PreAuthorize("hasRole('MSSP_ADMIN')")
public class PermissionController {

    private final PermissionService svc;

    public PermissionController(PermissionService svc) { this.svc = svc; }

    @Operation(summary = "List permissions", operationId = "listPermissions")
    @GetMapping
    public List<PermissionDto> list() { return svc.list(); }

    @Operation(summary = "Get permission", operationId = "getPermission")
    @GetMapping("/{permissionId}")
    public PermissionDto get(@PathVariable("permissionId") Long id) { return svc.get(id); }

    @Operation(summary = "Create permission", operationId = "createPermission")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PermissionDto create(@Valid @RequestBody CreatePermissionRequest req) { return svc.create(req); }

    @Operation(summary = "Delete permission", operationId = "deletePermission")
    @DeleteMapping("/{permissionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable("permissionId") Long id) { svc.delete(id); }
}
