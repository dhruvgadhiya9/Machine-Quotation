package com.textilequote.user;

import com.textilequote.common.entity.RecordStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class UserDtos {

    public static final String PASSWORD_RULE = "^(?=.*[A-Za-z])(?=.*\\d).{8,72}$";
    public static final String PASSWORD_MESSAGE = "Password must be 8-72 characters and contain letters and numbers";
    public static final String MOBILE_RULE = "^$|^[+0-9 ()-]{7,20}$";

    private UserDtos() {
    }

    public record UserResponse(Long id, String fullName, String email, String mobile, String designation,
                               Long roleId, String roleCode, String roleName, RecordStatus status,
                               Instant lastLoginAt, Instant createdAt) {
        public static UserResponse of(User u) {
            return new UserResponse(u.getId(), u.getFullName(), u.getEmail(), u.getMobile(), u.getDesignation(),
                    u.getRole().getId(), u.getRole().getCode(), u.getRole().getName(), u.getStatus(),
                    u.getLastLoginAt(), u.getCreatedAt());
        }
    }

    public record UserSummary(Long id, String fullName, String email) {
        public static UserSummary of(User u) {
            return new UserSummary(u.getId(), u.getFullName(), u.getEmail());
        }
    }

    public record CreateUserRequest(
            @NotBlank @Size(max = 150) String fullName,
            @NotBlank @Email @Size(max = 190) String email,
            @Pattern(regexp = MOBILE_RULE, message = "Invalid mobile number") String mobile,
            @Size(max = 100) String designation,
            @NotNull Long roleId,
            @NotBlank @Pattern(regexp = PASSWORD_RULE, message = PASSWORD_MESSAGE) String password) {
    }

    public record UpdateUserRequest(
            @NotBlank @Size(max = 150) String fullName,
            @Pattern(regexp = MOBILE_RULE, message = "Invalid mobile number") String mobile,
            @Size(max = 100) String designation,
            @NotNull Long roleId) {
    }

    public record ResetUserPasswordRequest(
            @NotBlank @Pattern(regexp = PASSWORD_RULE, message = PASSWORD_MESSAGE) String password) {
    }
}
