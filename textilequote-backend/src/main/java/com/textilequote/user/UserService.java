package com.textilequote.user;

import com.textilequote.audit.AuditService;
import com.textilequote.auth.UserSessionRepository;
import com.textilequote.common.api.PageRequests;
import com.textilequote.common.api.PageResponse;
import com.textilequote.common.entity.RecordStatus;
import com.textilequote.common.exception.BusinessException;
import com.textilequote.common.exception.NotFoundException;
import com.textilequote.common.security.CurrentUser;
import com.textilequote.common.security.PermissionCodes;
import com.textilequote.common.security.SecurityUtils;
import com.textilequote.role.Role;
import com.textilequote.role.RoleService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final RoleService roleService;
    private final PasswordEncoder passwordEncoder;
    private final UserSessionRepository sessionRepository;
    private final AuditService auditService;

    public UserService(UserRepository userRepository, RoleService roleService, PasswordEncoder passwordEncoder,
                       UserSessionRepository sessionRepository, AuditService auditService) {
        this.userRepository = userRepository;
        this.roleService = roleService;
        this.passwordEncoder = passwordEncoder;
        this.sessionRepository = sessionRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<UserDtos.UserResponse> search(String q, RecordStatus status, int page, int size, String sort) {
        var pageable = PageRequests.of(page, size, sort, Set.of("fullName", "email", "createdAt", "lastLoginAt"),
                "fullName");
        return PageResponse.of(userRepository.search(SecurityUtils.companyId(), blankToNull(q), status, pageable),
                UserDtos.UserResponse::of);
    }

    @Transactional(readOnly = true)
    public User find(Long id) {
        return userRepository.findByIdAndCompanyId(id, SecurityUtils.companyId())
                .orElseThrow(() -> new NotFoundException("User", id));
    }

    @Transactional(readOnly = true)
    public UserDtos.UserResponse get(Long id) {
        return UserDtos.UserResponse.of(find(id));
    }

    @Transactional(readOnly = true)
    public List<UserDtos.UserSummary> approvers() {
        return userRepository.findActiveWithPermission(SecurityUtils.companyId(), PermissionCodes.APPROVE_QUOTATIONS)
                .stream().map(UserDtos.UserSummary::of).toList();
    }

    @Transactional
    public UserDtos.UserResponse create(UserDtos.CreateUserRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw BusinessException.field("email", "An account with this email already exists");
        }
        Role role = roleService.find(request.roleId());
        User user = new User();
        user.setCompanyId(SecurityUtils.companyId());
        user.setRole(role);
        user.setFullName(request.fullName().trim());
        user.setEmail(email);
        user.setMobile(request.mobile());
        user.setDesignation(request.designation());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setPasswordChangedAt(Instant.now());
        userRepository.save(user);
        auditService.record("USER", user.getId(), "CREATED", Map.of("email", email, "role", role.getCode()));
        return UserDtos.UserResponse.of(user);
    }

    @Transactional
    public UserDtos.UserResponse update(Long id, UserDtos.UpdateUserRequest request) {
        User user = find(id);
        Role role = roleService.find(request.roleId());
        if (!role.getId().equals(user.getRole().getId())) {
            guardOwnerChange(user, "change the role of");
            if (user.getId().equals(SecurityUtils.current().userId())) {
                throw new BusinessException("You cannot change your own role");
            }
        }
        user.setFullName(request.fullName().trim());
        user.setMobile(request.mobile());
        user.setDesignation(request.designation());
        user.setRole(role);
        auditService.record("USER", user.getId(), "UPDATED", Map.of("role", role.getCode()));
        return UserDtos.UserResponse.of(user);
    }

    @Transactional
    public UserDtos.UserResponse setStatus(Long id, RecordStatus status) {
        User user = find(id);
        CurrentUser current = SecurityUtils.current();
        if (status == RecordStatus.INACTIVE) {
            if (user.getId().equals(current.userId())) {
                throw new BusinessException("You cannot deactivate your own account");
            }
            guardOwnerChange(user, "deactivate");
            sessionRepository.revokeAllForUser(user.getId(), Instant.now());
        }
        user.setStatus(status);
        auditService.record("USER", user.getId(), status == RecordStatus.ACTIVE ? "ACTIVATED" : "DEACTIVATED");
        return UserDtos.UserResponse.of(user);
    }

    @Transactional
    public void resetPassword(Long id, String password) {
        User user = find(id);
        guardOwnerChange(user, "reset the password of");
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setPasswordChangedAt(Instant.now());
        sessionRepository.revokeAllForUser(user.getId(), Instant.now());
        auditService.record("USER", user.getId(), "PASSWORD_RESET_BY_ADMIN");
    }

    /** Only an owner may modify another owner, and the last active owner must remain. */
    private void guardOwnerChange(User target, String action) {
        if (!PermissionCodes.ROLE_COMPANY_OWNER.equals(target.getRole().getCode())) {
            return;
        }
        if (!PermissionCodes.ROLE_COMPANY_OWNER.equals(SecurityUtils.current().roleCode())) {
            throw new BusinessException("Only a company owner can " + action + " an owner account");
        }
        if (userRepository.countActiveByRoleCode(target.getCompanyId(), PermissionCodes.ROLE_COMPANY_OWNER) <= 1) {
            throw new BusinessException("The company must keep at least one active owner");
        }
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
