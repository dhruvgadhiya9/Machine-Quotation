package com.textilequote.common.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;

@Service
public class JwtService {

    private final JwtProperties properties;
    private final SecretKey key;

    public JwtService(JwtProperties properties) {
        if (properties.secret() == null || properties.secret().length() < 48) {
            throw new IllegalStateException("app.jwt.secret (JWT_SECRET) must be set to at least 48 characters");
        }
        this.properties = properties;
        this.key = Keys.hmacShaKeyFor(properties.secret().getBytes(StandardCharsets.UTF_8));
    }

    public record AccessClaims(Long userId, Long companyId, Long sessionId) {
    }

    public String createAccessToken(Long userId, Long companyId, Long sessionId) {
        Instant now = Instant.now();
        return Jwts.builder()
                .issuer(properties.issuer())
                .subject(userId.toString())
                .claim("cid", companyId)
                .claim("sid", sessionId)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(accessTokenTtl())))
                .signWith(key)
                .compact();
    }

    public Optional<AccessClaims> parse(String token) {
        try {
            Claims claims = Jwts.parser().verifyWith(key).requireIssuer(properties.issuer()).build()
                    .parseSignedClaims(token).getPayload();
            return Optional.of(new AccessClaims(Long.valueOf(claims.getSubject()),
                    claims.get("cid", Long.class), claims.get("sid", Long.class)));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    public Duration accessTokenTtl() {
        return Duration.ofMinutes(properties.accessTokenMinutes());
    }

    public Duration refreshTokenTtl() {
        return Duration.ofDays(properties.refreshTokenDays());
    }
}
