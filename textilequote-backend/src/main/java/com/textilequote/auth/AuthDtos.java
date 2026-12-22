package com.textilequote.auth;

import com.textilequote.company.CompanyDtos;
import com.textilequote.user.UserDtos;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record RegisterRequest(
            @NotBlank @Size(max = 200) String companyName,
            @Pattern(regexp = CompanyDtos.GSTIN_RULE, message = "Invalid GSTIN") String gstin,
            @Size(max = 100) String state,
            @Pattern(regexp = CompanyDtos.STATE_CODE_RULE, message = "State code must be 2 digits") String stateCode,
            @Size(max = 100) String city,
            @NotBlank @Size(max = 150) String ownerName,
            @NotBlank @Email @Size(max = 190) String email,
            @Pattern(regexp = UserDtos.MOBILE_RULE, message = "Invalid mobile number") String mobile,
            @NotBlank @Pattern(regexp = UserDtos.PASSWORD_RULE, message = UserDtos.PASSWORD_MESSAGE) String password) {
    }

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password, @Size(max = 200) String device) {
    }

    public record RefreshRequest(@NotBlank String refreshToken) {
    }

    public record ForgotPasswordRequest(@NotBlank @Email String email) {
    }

    public record ResetPasswordRequest(
            @NotBlank String token,
            @NotBlank @Pattern(regexp = UserDtos.PASSWORD_RULE, message = UserDtos.PASSWORD_MESSAGE) String password) {
    }

    public record ChangePasswordRequest(
            @NotBlank String currentPassword,
            @NotBlank @Pattern(regexp = UserDtos.PASSWORD_RULE, message = UserDtos.PASSWORD_MESSAGE) String newPassword) {
    }

    public record CompanyInfo(Long id, String name) {
    }

    public record MeResponse(Long id, String fullName, String email, String mobile, String designation,
                             String roleCode, String roleName, List<String> permissions, CompanyInfo company) {
    }

    public record TokenResponse(String accessToken, String refreshToken, long expiresInSeconds, MeResponse user) {
    }

    public record SessionResponse(Long id, String deviceInfo, String ipAddress, Instant createdAt, Instant lastUsedAt,
                                  Instant expiresAt, boolean current) {
    }
}
