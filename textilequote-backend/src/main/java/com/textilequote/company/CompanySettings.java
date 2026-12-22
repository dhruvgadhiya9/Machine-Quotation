package com.textilequote.company;

import com.textilequote.common.entity.TenantEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "company_settings")
@Getter
@Setter
public class CompanySettings extends TenantEntity {

    @Column(nullable = false)
    private String quotationPrefix = "QT";
    @Column(nullable = false)
    private int quotationStartSequence = 1;
    @Column(nullable = false)
    private int quotationSequenceDigits = 4;
    @Column(nullable = false)
    private int defaultValidityDays = 30;
    @Column(nullable = false)
    private boolean approvalRequired;
    @Column(nullable = false)
    private boolean roundOffEnabled = true;
    @Column(nullable = false)
    private String defaultTemplateCode = "STANDARD_QUOTATION";
    @Column(columnDefinition = "TEXT")
    private String defaultPaymentTerms;
    @Column(columnDefinition = "TEXT")
    private String defaultDeliveryTerms;
    @Column(columnDefinition = "TEXT")
    private String defaultWarrantyTerms;
    @Column(columnDefinition = "TEXT")
    private String defaultInstallationTerms;
    @Column(columnDefinition = "TEXT")
    private String defaultOtherConditions;

    @Version
    private long version;
}
