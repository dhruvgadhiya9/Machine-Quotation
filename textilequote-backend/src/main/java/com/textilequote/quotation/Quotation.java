package com.textilequote.quotation;

import com.textilequote.common.entity.TenantEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** Quotation header. Content lives in {@link QuotationVersion}s; the fields here are listing caches. */
@Entity
@Table(name = "quotations")
@Getter
@Setter
public class Quotation extends TenantEntity {

    @Column(nullable = false, updatable = false)
    private String quotationNumber;
    @Column(nullable = false, updatable = false)
    private int sequenceYear;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private QuotationStatus status = QuotationStatus.DRAFT;
    @Column(nullable = false)
    private Long customerId;
    @Column(nullable = false, updatable = false)
    private Long createdBy;
    @Column(nullable = false)
    private int currentVersionNo = 1;
    @Column(nullable = false)
    private LocalDate quotationDate;
    private LocalDate validUntil;
    @Column(nullable = false)
    private String currency;
    @Column(nullable = false, precision = 17, scale = 2)
    private BigDecimal grandTotal = BigDecimal.ZERO;
    @Column(nullable = false)
    private String customerName;
    @Column(nullable = false)
    private Instant statusChangedAt = Instant.now();
    @Version
    private long version;
}
