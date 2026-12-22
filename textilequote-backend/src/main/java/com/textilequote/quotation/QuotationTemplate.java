package com.textilequote.quotation;

import com.textilequote.common.entity.TenantEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "quotation_templates")
@Getter
@Setter
public class QuotationTemplate extends TenantEntity {

    public static final String STANDARD = "STANDARD_QUOTATION";
    public static final String DETAILED = "DETAILED_TECHNICAL_QUOTATION";
    public static final String EXPORT = "EXPORT_QUOTATION";

    @Column(nullable = false, updatable = false)
    private String code;
    @Column(nullable = false)
    private String name;
    private String description;
    @Column(nullable = false)
    private String accentColor = "#1f4e79";
    @Column(nullable = false)
    private boolean showImages = true;
    @Column(nullable = false)
    private boolean showSpecs = true;
    @Column(nullable = false)
    private boolean showBank = true;
    @Column(nullable = false)
    private boolean showHsn = true;
    private String footerText;
    @Column(nullable = false)
    private boolean active = true;
}
