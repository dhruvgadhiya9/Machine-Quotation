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

/** A generated, stored document of an issued quotation version. Content never changes once created. */
@Entity
@Table(name = "quotation_documents")
@Getter
@Setter
public class QuotationDocument extends TenantEntity {

    public enum Type { ISSUED_PDF }

    @Column(nullable = false, updatable = false)
    private Long quotationId;
    @Column(nullable = false, updatable = false)
    private Long versionId;
    @Column(nullable = false, updatable = false)
    private Long fileId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private Type documentType = Type.ISSUED_PDF;
    @Column(nullable = false, updatable = false)
    private String templateCode;
    @Column(nullable = false, updatable = false)
    private String sha256;
    private String shareTokenHash;
    private Instant shareExpiresAt;
    @Column(updatable = false)
    private Long createdBy;
}
