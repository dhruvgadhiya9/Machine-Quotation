package com.textilequote.audit;

import com.textilequote.common.entity.TenantEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "audit_logs")
@Getter
@Setter
public class AuditLog extends TenantEntity {

    private Long userId;
    @Column(nullable = false)
    private String entityType;
    private Long entityId;
    @Column(nullable = false)
    private String action;
    @Column(columnDefinition = "TEXT")
    private String details;
    private String ipAddress;
}
