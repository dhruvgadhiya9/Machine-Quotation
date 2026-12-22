package com.textilequote.role;

import com.textilequote.common.api.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Roles & permissions")
public class RoleController {

    private final RoleService roleService;

    public RoleController(RoleService roleService) {
        this.roleService = roleService;
    }

    @GetMapping("/permissions")
    @PreAuthorize("hasAuthority('VIEW_USERS')")
    public ApiResponse<List<RoleDtos.PermissionResponse>> permissions() {
        return ApiResponse.ok(roleService.permissions());
    }

    @GetMapping("/roles")
    @PreAuthorize("hasAuthority('VIEW_USERS')")
    public ApiResponse<List<RoleDtos.RoleResponse>> roles() {
        return ApiResponse.ok(roleService.list());
    }

    @PostMapping("/roles")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('MANAGE_ROLES')")
    public ApiResponse<RoleDtos.RoleResponse> create(@Valid @RequestBody RoleDtos.RoleRequest request) {
        return ApiResponse.ok(roleService.create(request));
    }

    @PutMapping("/roles/{id}")
    @PreAuthorize("hasAuthority('MANAGE_ROLES')")
    public ApiResponse<RoleDtos.RoleResponse> update(@PathVariable Long id,
                                                     @Valid @RequestBody RoleDtos.RoleRequest request) {
        return ApiResponse.ok(roleService.update(id, request));
    }

    @DeleteMapping("/roles/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('MANAGE_ROLES')")
    public void delete(@PathVariable Long id) {
        roleService.delete(id);
    }
}
