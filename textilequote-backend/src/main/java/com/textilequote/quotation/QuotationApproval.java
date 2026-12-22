package com.textilequote.quotation;

import com.textilequote.common.entity.TenantEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "quotation_approvals")
@Getter
@Setter
public class QuotationApproval extends TenantEntity {

    public enum Status { PENDING, APPROVED, REJECTED, WITHDRAWN }

    @Column(nullable = false, updatable = false)
    private Long quotationId;
    @Column(nullable = false, updatable = false)
    private Long versionId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.PENDING;
    @Column(nullable = false, updatable = false)
    private Long submittedBy;
    @Column(columnDefinition = "TEXT")
    private String submitComment;
    private Long approverId;
    private Long decidedBy;
    private Instant decidedAt;
    @Column(columnDefinition = "TEXT")
    private String decisionComment;
}
