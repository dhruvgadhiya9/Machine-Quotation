package com.textilequote.role;

import com.textilequote.audit.AuditService;
import com.textilequote.common.exception.BusinessException;
import com.textilequote.common.exception.NotFoundException;
import com.textilequote.common.security.PermissionCodes;
import com.textilequote.common.security.SecurityUtils;
import com.textilequote.company.Company;
import com.textilequote.company.CompanyInitializer;
import com.textilequote.permission.Permission;
import com.textilequote.permission.PermissionRepository;
import com.textilequote.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class RoleService implements CompanyInitializer {

    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public RoleService(RoleRepository roleRepository, PermissionRepository permissionRepository,
                       UserRepository userRepository, AuditService auditService) {
        this.roleRepository = roleRepository;
        this.permissionRepository = permissionRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    @Override
    public int order() {
        return 0;
    }

    @Override
    public void initialize(Company company) {
        for (PermissionCodes.DefaultRole def : PermissionCodes.DEFAULT_ROLES) {
            Role role = new Role();
            role.setCompanyId(company.getId());
            role.setCode(def.code());
            role.setName(def.name());
            role.setDescription(def.description());
            role.setSystemRole(true);
            role.setPermissions(new HashSet<>(permissionRepository.findByCodeIn(def.permissions())));
            roleRepository.save(role);
        }
    }

    @Transactional(readOnly = true)
    public List<RoleDtos.PermissionResponse> permissions() {
        return permissionRepository.findAllByOrderByModuleAscCodeAsc().stream()
                .map(RoleDtos.PermissionResponse::of).toList();
    }

    @Transactional(readOnly = true)
    public List<RoleDtos.RoleResponse> list() {
        return roleRepository.findByCompanyIdOrderBySystemRoleDescNameAsc(SecurityUtils.companyId()).stream()
                .map(RoleDtos.RoleResponse::of).toList();
    }

    @Transactional(readOnly = true)
    public Role find(Long id) {
        return roleRepository.findByIdAndCompanyId(id, SecurityUtils.companyId())
                .orElseThrow(() -> new NotFoundException("Role", id));
    }

    @Transactional
    public RoleDtos.RoleResponse create(RoleDtos.RoleRequest request) {
        Long companyId = SecurityUtils.companyId();
        String code = "CUSTOM_" + request.name().trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "_");
        if (code.length() > 60) {
            code = code.substring(0, 60);
        }
        if (roleRepository.existsByCompanyIdAndCode(companyId, code)) {
            throw BusinessException.conflict("A role with this name already exists");
        }
        Role role = new Role();
        role.setCompanyId(companyId);
        role.setCode(code);
        role.setName(request.name().trim());
        role.setDescription(request.description());
        role.setSystemRole(false);
        role.setPermissions(resolvePermissions(request.permissions()));
        roleRepository.save(role);
        auditService.record("ROLE", role.getId(), "CREATED", Map.of("name", role.getName()));
        return RoleDtos.RoleResponse.of(role);
    }

    @Transactional
    public RoleDtos.RoleResponse update(Long id, RoleDtos.RoleRequest request) {
        Role role = find(id);
        if (PermissionCodes.ROLE_COMPANY_OWNER.equals(role.getCode())) {
            throw new BusinessException("The Company Owner role always has every permission and cannot be edited");
        }
        role.setName(request.name().trim());
        role.setDescription(request.description());
        role.setPermissions(resolvePermissions(request.permissions()));
        auditService.record("ROLE", role.getId(), "UPDATED",
                Map.of("permissions", request.permissions()));
        return RoleDtos.RoleResponse.of(role);
    }

    @Transactional
    public void delete(Long id) {
        Role role = find(id);
        if (role.isSystemRole()) {
            throw new BusinessException("System roles cannot be deleted");
        }
        if (userRepository.countByRoleId(role.getId()) > 0) {
            throw BusinessException.conflict("Reassign the employees using this role before deleting it");
        }
        roleRepository.delete(role);
        auditService.record("ROLE", id, "DELETED", Map.of("name", role.getName()));
    }

    private Set<Permission> resolvePermissions(Set<String> codes) {
        List<Permission> found = permissionRepository.findByCodeIn(codes);
        if (found.size() != codes.size()) {
            throw BusinessException.field("permissions", "Unknown permission code");
        }
        return new HashSet<>(found);
    }
}
