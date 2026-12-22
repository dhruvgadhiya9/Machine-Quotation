package com.textilequote.quotation;

import com.textilequote.common.entity.TenantEntity;
import com.textilequote.tax.GstClassification;
import com.textilequote.tax.PricingEngine;
import com.textilequote.tax.PricingType;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PreRemove;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** A quotation line. Descriptive catalogue data is copied so later catalogue edits never change it. */
@Entity
@Table(name = "quotation_items")
@Getter
@Setter
public class QuotationItem extends TenantEntity {

    public enum ChargeType { INSTALLATION, TRANSPORTATION, PACKING, OTHER }

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "version_id", updatable = false)
    private QuotationVersion quotationVersion;
    @Column(nullable = false)
    private int lineNo;
    @Enumerated(EnumType.STRING)
    @Column(name = "item_type", nullable = false)
    private PricingEngine.LineKind itemType;
    private Long machineId;
    private Long accessoryId;
    @Enumerated(EnumType.STRING)
    private ChargeType chargeType;
    private String itemCode;
    @Column(nullable = false)
    private String name;
    @Column(columnDefinition = "TEXT")
    private String description;
    private String brand;
    private String modelNumber;
    private String categoryName;
    private String hsnCode;
    @Column(nullable = false)
    private String unit;
    private String warrantyText;
    private Long imageFileId;
    @Column(nullable = false)
    private boolean showSpecs = true;

    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal quantity;
    @Column(precision = 15, scale = 2)
    private BigDecimal cataloguePrice;
    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal unitPrice;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PricingType pricingType;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PricingEngine.DiscountType discountType = PricingEngine.DiscountType.NONE;
    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal discountValue = BigDecimal.ZERO;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private GstClassification gstClassification;
    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal gstRate;

    @Column(nullable = false, precision = 17, scale = 2)
    private BigDecimal grossAmount;
    @Column(nullable = false, precision = 17, scale = 2)
    private BigDecimal itemDiscountAmount;
    @Column(nullable = false, precision = 17, scale = 2)
    private BigDecimal documentDiscountAmount;
    @Column(nullable = false, precision = 17, scale = 2)
    private BigDecimal taxableAmount;
    @Column(nullable = false, precision = 6, scale = 3)
    private BigDecimal cgstRate = BigDecimal.ZERO;
    @Column(nullable = false, precision = 17, scale = 2)
    private BigDecimal cgstAmount = BigDecimal.ZERO;
    @Column(nullable = false, precision = 6, scale = 3)
    private BigDecimal sgstRate = BigDecimal.ZERO;
    @Column(nullable = false, precision = 17, scale = 2)
    private BigDecimal sgstAmount = BigDecimal.ZERO;
    @Column(nullable = false, precision = 6, scale = 3)
    private BigDecimal igstRate = BigDecimal.ZERO;
    @Column(nullable = false, precision = 17, scale = 2)
    private BigDecimal igstAmount = BigDecimal.ZERO;
    @Column(nullable = false, precision = 17, scale = 2)
    private BigDecimal totalAmount;

    @OneToMany(mappedBy = "item", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("displayOrder ASC")
    private List<QuotationItemSpec> specs = new ArrayList<>();

    @PreUpdate
    @PreRemove
    void refuseChangesToIssuedVersions() {
        if (quotationVersion != null && quotationVersion.isLockedWhenLoaded()) {
            throw new IllegalStateException("Items of an issued quotation version are immutable");
        }
    }

    public BigDecimal effectiveRate() {
        return igstRate.signum() > 0 ? igstRate : cgstRate.add(sgstRate);
    }
}
