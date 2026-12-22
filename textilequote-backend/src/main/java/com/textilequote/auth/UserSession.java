package com.textilequote.auth;

import com.textilequote.common.entity.TenantEntity;
import com.textilequote.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/** A refresh-token session (one per login / device). Only the SHA-256 hash of the token is stored. */
@Entity
@Table(name = "user_sessions")
@Getter
@Setter
public class UserSession extends TenantEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(nullable = false)
    private String refreshTokenHash;
    private String deviceInfo;
    private String ipAddress;
    @Column(nullable = false)
    private Instant expiresAt;
    private Instant lastUsedAt;
    private Instant revokedAt;

    public boolean isActive() {
        return revokedAt == null && expiresAt.isAfter(Instant.now());
    }
}
