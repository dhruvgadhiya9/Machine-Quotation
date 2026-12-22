package com.textilequote.quotation;

import com.textilequote.common.entity.TenantEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "quotation_status_history")
@Getter
@Setter
public class QuotationStatusHistory extends TenantEntity {

    @Column(nullable = false)
    private Long quotationId;
    @Column(nullable = false)
    private int versionNo;
    @Enumerated(EnumType.STRING)
    private QuotationStatus fromStatus;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private QuotationStatus toStatus;
    private Long changedBy;
    @Column(columnDefinition = "TEXT")
    private String comment;
}
