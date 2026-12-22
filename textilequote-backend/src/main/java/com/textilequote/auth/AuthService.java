package com.textilequote.auth;

import com.textilequote.audit.AuditService;
import com.textilequote.common.entity.RecordStatus;
import com.textilequote.common.exception.BusinessException;
import com.textilequote.common.security.CurrentUser;
import com.textilequote.common.security.JwtService;
import com.textilequote.common.security.PermissionCodes;
import com.textilequote.common.security.SecurityUtils;
import com.textilequote.common.util.Hashing;
import com.textilequote.company.Company;
import com.textilequote.company.CompanyInitializer;
import com.textilequote.company.CompanyRepository;
import com.textilequote.company.CompanySettings;
import com.textilequote.company.CompanySettingsRepository;
import com.textilequote.permission.Permission;
import com.textilequote.role.Role;
import com.textilequote.role.RoleRepository;
import com.textilequote.user.User;
import com.textilequote.user.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@Service
public class AuthService {

    private static final Duration RESET_TOKEN_TTL = Duration.ofMinutes(30);
    private static final String INVALID_CREDENTIALS = "Invalid email or password";

    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final CompanySettingsRepository settingsRepository;
    private final RoleRepository roleRepository;
    private final UserSessionRepository sessionRepository;
    private final PasswordResetTokenRepository resetTokenRepository;
    private final List<CompanyInitializer> initializers;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final MailService mailService;
    private final AuditService auditService;
    private final String frontendUrl;
    /** Used to spend comparable time on unknown emails, so response timing does not reveal accounts. */
    private final String dummyHash;

    public AuthService(UserRepository userRepository, CompanyRepository companyRepository,
                       CompanySettingsRepository settingsRepository, RoleRepository roleRepository,
                       UserSessionRepository sessionRepository, PasswordResetTokenRepository resetTokenRepository,
                       List<CompanyInitializer> initializers, PasswordEncoder passwordEncoder, JwtService jwtService,
                       MailService mailService, AuditService auditService,
                       @Value("${app.frontend-url}") String frontendUrl) {
        this.userRepository = userRepository;
        this.companyRepository = companyRepository;
        this.settingsRepository = settingsRepository;
        this.roleRepository = roleRepository;
        this.sessionRepository = sessionRepository;
        this.resetTokenRepository = resetTokenRepository;
        this.initializers = initializers.stream().sorted(Comparator.comparingInt(CompanyInitializer::order)).toList();
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.mailService = mailService;
        this.auditService = auditService;
        this.frontendUrl = frontendUrl;
        this.dummyHash = passwordEncoder.encode("dummy-password-for-timing");
    }

    @Transactional
    public AuthDtos.TokenResponse register(AuthDtos.RegisterRequest r) {
        String email = r.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw BusinessException.field("email", "An account with this email already exists");
        }
        Company company = new Company();
        company.setName(r.companyName().trim());
        company.setGstin(blankToNull(r.gstin()));
        company.setState(r.state());
        company.setStateCode(blankToNull(r.stateCode()) != null ? r.stateCode()
                : (company.getGstin() != null ? company.getGstin().substring(0, 2) : null));
        company.setCity(r.city());
        company.setEmail(email);
        company.setMobile(r.mobile());
        if (company.getGstin() != null && company.getGstin().length() >= 12) {
            company.setPan(company.getGstin().substring(2, 12));
        }
        companyRepository.save(company);

        CompanySettings settings = new CompanySettings();
        settings.setCompanyId(company.getId());
        settings.setDefaultPaymentTerms("50% advance with purchase order, balance before dispatch.");
        settings.setDefaultDeliveryTerms("Within 8-10 weeks from the date of confirmed order and advance payment.");
        settings.setDefaultWarrantyTerms("12 months from the date of installation against manufacturing defects.");
        settings.setDefaultInstallationTerms("Installation and commissioning by our engineers. Customer to provide foundation, power and utilities.");
        settings.setDefaultOtherConditions("Prices are subject to change without notice. Subject to local jurisdiction.");
        settingsRepository.save(settings);

        initializers.forEach(init -> init.initialize(company));

        Role ownerRole = roleRepository.findByCompanyIdAndCode(company.getId(), PermissionCodes.ROLE_COMPANY_OWNER)
                .orElseThrow();
        User owner = new User();
        owner.setCompanyId(company.getId());
        owner.setCompany(company);
        owner.setRole(ownerRole);
        owner.setFullName(r.ownerName().trim());
        owner.setEmail(email);
        owner.setMobile(r.mobile());
        owner.setDesignation("Owner");
        owner.setPasswordHash(passwordEncoder.encode(r.password()));
        owner.setPasswordChangedAt(Instant.now());
        userRepository.save(owner);

        auditService.record(company.getId(), owner.getId(), "COMPANY", company.getId(), "REGISTERED",
                Map.of("name", company.getName()));
        return issueTokens(owner, null);
    }

    @Transactional(noRollbackFor = BusinessException.class)
    public AuthDtos.TokenResponse login(AuthDtos.LoginRequest r) {
        Optional<User> found = userRepository.findByEmailIgnoreCase(r.email().trim());
        if (found.isEmpty()) {
            passwordEncoder.matches(r.password(), dummyHash);
            throw new BusinessException(HttpStatus.UNAUTHORIZED, INVALID_CREDENTIALS);
        }
        User user = found.get();
        if (!passwordEncoder.matches(r.password(), user.getPasswordHash())) {
            auditService.record(user.getCompanyId(), user.getId(), "USER", user.getId(), "LOGIN_FAILED", null);
            throw new BusinessException(HttpStatus.UNAUTHORIZED, INVALID_CREDENTIALS);
        }
        if (user.getStatus() != RecordStatus.ACTIVE || user.getCompany().getStatus() != RecordStatus.ACTIVE) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "This account is deactivated. Contact your administrator.");
        }
        user.setLastLoginAt(Instant.now());
        auditService.record(user.getCompanyId(), user.getId(), "USER", user.getId(), "LOGIN", null);
        return issueTokens(user, r.device());
    }

    /** Rotates the refresh token: the presented token becomes invalid and a new pair is returned. */
    @Transactional
    public AuthDtos.TokenResponse refresh(String refreshToken) {
        UserSession session = sessionRepository.findByRefreshTokenHash(Hashing.sha256Hex(refreshToken))
                .orElseThrow(() -> new BusinessException(HttpStatus.UNAUTHORIZED, "Session expired. Please sign in again."));
        User user = session.getUser();
        if (!session.isActive() || user.getStatus() != RecordStatus.ACTIVE
                || user.getCompany().getStatus() != RecordStatus.ACTIVE) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "Session expired. Please sign in again.");
        }
        String newToken = Hashing.randomToken(32);
        session.setRefreshTokenHash(Hashing.sha256Hex(newToken));
        session.setLastUsedAt(Instant.now());
        session.setIpAddress(SecurityUtils.clientIp());
        User loaded = userRepository.findByEmailIgnoreCase(user.getEmail()).orElseThrow();
        return new AuthDtos.TokenResponse(
                jwtService.createAccessToken(user.getId(), user.getCompanyId(), session.getId()), newToken,
                jwtService.accessTokenTtl().toSeconds(), me(loaded));
    }

    @Transactional
    public void logout(String refreshToken) {
        sessionRepository.findByRefreshTokenHash(Hashing.sha256Hex(refreshToken)).ifPresent(s -> {
            if (s.getRevokedAt() == null) {
                s.setRevokedAt(Instant.now());
                auditService.record(s.getCompanyId(), s.getUser().getId(), "USER", s.getUser().getId(), "LOGOUT", null);
            }
        });
    }

    /** Always succeeds from the caller's point of view, so it cannot be used to discover accounts. */
    @Transactional
    public void forgotPassword(String email) {
        userRepository.findByEmailIgnoreCase(email.trim()).filter(u -> u.getStatus() == RecordStatus.ACTIVE)
                .ifPresent(user -> {
                    String token = Hashing.randomToken(32);
                    PasswordResetToken reset = new PasswordResetToken();
                    reset.setUser(user);
                    reset.setTokenHash(Hashing.sha256Hex(token));
                    reset.setExpiresAt(Instant.now().plus(RESET_TOKEN_TTL));
                    resetTokenRepository.save(reset);
                    String link = frontendUrl + "/reset-password?token=" + token;
                    mailService.send(user.getEmail(), "Reset your TextileQuote password",
                            "Hello " + user.getFullName() + ",\n\nUse the link below to set a new password. "
                                    + "It expires in 30 minutes.\n\n" + link
                                    + "\n\nIf you did not request this, you can ignore this email.");
                    auditService.record(user.getCompanyId(), user.getId(), "USER", user.getId(),
                            "PASSWORD_RESET_REQUESTED", null);
                });
    }

    @Transactional
    public void resetPassword(String token, String newPassword) {
        PasswordResetToken reset = resetTokenRepository.findByTokenHash(Hashing.sha256Hex(token))
                .filter(t -> t.getUsedAt() == null && t.getExpiresAt().isAfter(Instant.now()))
                .orElseThrow(() -> new BusinessException("This reset link is invalid or has expired"));
        User user = reset.getUser();
        reset.setUsedAt(Instant.now());
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setPasswordChangedAt(Instant.now());
        sessionRepository.revokeAllForUser(user.getId(), Instant.now());
        auditService.record(user.getCompanyId(), user.getId(), "USER", user.getId(), "PASSWORD_RESET", null);
    }

    @Transactional
    public void changePassword(String currentPassword, String newPassword) {
        CurrentUser current = SecurityUtils.current();
        User user = userRepository.findByIdAndCompanyId(current.userId(), current.companyId()).orElseThrow();
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw BusinessException.field("currentPassword", "Current password is incorrect");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setPasswordChangedAt(Instant.now());
        // sign out every other device; keep the current session
        sessionRepository.findActiveByUser(user.getId(), Instant.now()).stream()
                .filter(s -> !s.getId().equals(current.sessionId()))
                .forEach(s -> s.setRevokedAt(Instant.now()));
        auditService.record("USER", user.getId(), "PASSWORD_CHANGED");
    }

    @Transactional(readOnly = true)
    public AuthDtos.MeResponse me() {
        CurrentUser current = SecurityUtils.current();
        return me(userRepository.findByEmailIgnoreCase(current.email()).orElseThrow());
    }

    @Transactional(readOnly = true)
    public List<AuthDtos.SessionResponse> sessions() {
        CurrentUser current = SecurityUtils.current();
        return sessionRepository.findActiveByUser(current.userId(), Instant.now()).stream()
                .map(s -> new AuthDtos.SessionResponse(s.getId(), s.getDeviceInfo(), s.getIpAddress(), s.getCreatedAt(),
                        s.getLastUsedAt(), s.getExpiresAt(), s.getId().equals(current.sessionId())))
                .toList();
    }

    @Transactional
    public void revokeSession(Long sessionId) {
        CurrentUser current = SecurityUtils.current();
        UserSession session = sessionRepository.findById(sessionId)
                .filter(s -> s.getUser().getId().equals(current.userId()))
                .orElseThrow(() -> new com.textilequote.common.exception.NotFoundException("Session", sessionId));
        session.setRevokedAt(Instant.now());
        auditService.record("USER", current.userId(), "SESSION_REVOKED", Map.of("sessionId", sessionId));
    }

    private AuthDtos.TokenResponse issueTokens(User user, String device) {
        String refreshToken = Hashing.randomToken(32);
        UserSession session = new UserSession();
        session.setCompanyId(user.getCompanyId());
        session.setUser(user);
        session.setRefreshTokenHash(Hashing.sha256Hex(refreshToken));
        String deviceInfo = device != null && !device.isBlank() ? device : SecurityUtils.userAgent();
        session.setDeviceInfo(deviceInfo != null && deviceInfo.length() > 250 ? deviceInfo.substring(0, 250) : deviceInfo);
        session.setIpAddress(SecurityUtils.clientIp());
        session.setExpiresAt(Instant.now().plus(jwtService.refreshTokenTtl()));
        session.setLastUsedAt(Instant.now());
        sessionRepository.save(session);
        String access = jwtService.createAccessToken(user.getId(), user.getCompanyId(), session.getId());
        return new AuthDtos.TokenResponse(access, refreshToken, jwtService.accessTokenTtl().toSeconds(), me(user));
    }

    private AuthDtos.MeResponse me(User u) {
        Company company = u.getCompany() != null ? u.getCompany()
                : companyRepository.findById(u.getCompanyId()).orElseThrow();
        return new AuthDtos.MeResponse(u.getId(), u.getFullName(), u.getEmail(), u.getMobile(), u.getDesignation(),
                u.getRole().getCode(), u.getRole().getName(),
                u.getRole().getPermissions().stream().map(Permission::getCode).sorted().toList(),
                new AuthDtos.CompanyInfo(company.getId(), company.getName()));
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim().toUpperCase(Locale.ROOT);
    }
}
