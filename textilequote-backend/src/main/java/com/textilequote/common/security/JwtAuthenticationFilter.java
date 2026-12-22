package com.textilequote.common.security;

import com.textilequote.auth.UserSession;
import com.textilequote.auth.UserSessionRepository;
import com.textilequote.common.entity.RecordStatus;
import com.textilequote.user.User;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Authenticates bearer tokens. Besides verifying the JWT signature it checks that the session
 * has not been revoked and that user and company are still active, so logout, session revocation,
 * deactivation and permission changes take effect immediately.
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final UserSessionRepository sessionRepository;

    public JwtAuthenticationFilter(JwtService jwtService, UserSessionRepository sessionRepository) {
        this.jwtService = jwtService;
        this.sessionRepository = sessionRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            jwtService.parse(header.substring(7)).ifPresent(claims -> authenticate(claims, request));
        }
        chain.doFilter(request, response);
    }

    private void authenticate(JwtService.AccessClaims claims, HttpServletRequest request) {
        UserSession session = sessionRepository.findWithUserAndPermissions(claims.sessionId()).orElse(null);
        if (session == null || session.getRevokedAt() != null || session.getExpiresAt().isBefore(Instant.now())) {
            return;
        }
        User user = session.getUser();
        if (!user.getId().equals(claims.userId()) || !user.getCompanyId().equals(claims.companyId())
                || user.getStatus() != RecordStatus.ACTIVE || user.getCompany().getStatus() != RecordStatus.ACTIVE) {
            return;
        }
        Set<String> permissions = user.getRole().getPermissions().stream()
                .map(p -> p.getCode()).collect(Collectors.toUnmodifiableSet());
        CurrentUser principal = new CurrentUser(user.getId(), user.getCompanyId(), session.getId(), user.getEmail(),
                user.getFullName(), user.getRole().getCode(), permissions);
        var authorities = permissions.stream().map(SimpleGrantedAuthority::new).collect(Collectors.toSet());
        var authentication = new UsernamePasswordAuthenticationToken(principal, null, authorities);
        SecurityContextHolder.getContext().setAuthentication(authentication);
        request.setAttribute("tq.userId", user.getId());
    }
}
