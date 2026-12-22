package com.textilequote.role;

import com.textilequote.permission.Permission;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Comparator;
import java.util.List;
import java.util.Set;

public final class RoleDtos {

    private RoleDtos() {
    }

    public record PermissionResponse(String code, String module, String description) {
        public static PermissionResponse of(Permission p) {
            return new PermissionResponse(p.getCode(), p.getModule(), p.getDescription());
        }
    }

    public record RoleResponse(Long id, String code, String name, String description, boolean systemRole,
                               List<String> permissions) {
        public static RoleResponse of(Role role) {
            return new RoleResponse(role.getId(), role.getCode(), role.getName(), role.getDescription(),
                    role.isSystemRole(), role.getPermissions().stream().map(Permission::getCode)
                    .sorted(Comparator.naturalOrder()).toList());
        }
    }

    public record RoleRequest(
            @NotBlank @Size(max = 100) String name,
            @Size(max = 255) String description,
            @NotNull Set<@NotBlank String> permissions) {
    }
}
