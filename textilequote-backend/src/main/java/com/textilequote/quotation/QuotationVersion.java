package com.textilequote.quotation;

import com.textilequote.common.entity.TenantEntity;
import com.textilequote.tax.PricingEngine;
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
import jakarta.persistence.PostLoad;
import jakarta.persistence.PreRemove;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * One revision of a quotation. Once {@code locked} (issued) a version is immutable: the service
 * refuses edits and this entity refuses any database update or delete as a second line of defence.
 */
@Entity
@Table(name = "quotation_versions")
@Getter
@Setter
public class QuotationVersion extends TenantEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "quotation_id", updatable = false)
    private Quotation quotation;
    @Column(nullable = false, updatable = false)
    private int versionNo;
    @Column(nullable = false)
    private boolean locked;

    private String subject;
    private String reference;
    @Column(nullable = false)
    private LocalDate quotationDate;
    private LocalDate validUntil;
    @Column(nullable = false)
    private String currency;
    @Column(nullable = false)
    private String templateCode;

    @Column(nullable = false)
    private Long customerId;
    @Column(nullable = false)
    private String customerName;
    private String customerCode;
    private String customerGstin;
    private String customerContactPerson;
    private String customerMobile;
    private String customerEmail;
    private String customerStateCode;
    private String customerCountryCode;
    private Long billingAddressId;
    @Column(columnDefinition = "TEXT")
    private String billingAddress;
    private String billingStateCode;
    private Long shippingAddressId;
    @Column(columnDefinition = "TEXT")
    private String shippingAddress;
    private String shippingStateCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PricingEngine.SupplyType supplyType = PricingEngine.SupplyType.DOMESTIC;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PricingEngine.TaxTreatment taxTreatment = PricingEngine.TaxTreatment.INTRA_STATE;
    private String supplierStateCode;
    private String placeOfSupplyStateCode;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PricingEngine.DiscountType documentDiscountType = PricingEngine.DiscountType.NONE;
    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal documentDiscountValue = BigDecimal.ZERO;
    @Column(nullable = false)
    private boolean roundOffEnabled = true;

    @Column(columnDefinition = "TEXT")
    private String paymentTerms;
    @Column(columnDefinition = "TEXT")
    private String deliveryTerms;
    @Column(columnDefinition = "TEXT")
    private String warrantyTerms;
    @Column(columnDefinition = "TEXT")
    private String installationTerms;
    @Column(columnDefinition = "TEXT")
    private String validityTerms;
    @Column(columnDefinition = "TEXT")
    private String otherConditions;
    @Column(columnDefinition = "TEXT")
    private String customerNotes;
    @Column(columnDefinition = "TEXT")
    private String internalNotes;

    @Column(nullable = false, precision = 17, scale = 2)
    private BigDecimal subTotal = BigDecimal.ZERO;
    @Column(nullable = false, precision = 17, scale = 2)
    private BigDecimal itemDiscountTotal = BigDecimal.ZERO;
    @Column(nullable = false, precision = 17, scale = 2)
    private BigDecimal documentDiscountTotal = BigDecimal.ZERO;
    @Column(nullable = false, precision = 17, scale = 2)
    private BigDecimal taxableAmount = BigDecimal.ZERO;
    @Column(nullable = false, precision = 17, scale = 2)
    private BigDecimal cgstTotal = BigDecimal.ZERO;
    @Column(nullable = false, precision = 17, scale = 2)
    private BigDecimal sgstTotal = BigDecimal.ZERO;
    @Column(nullable = false, precision = 17, scale = 2)
    private BigDecimal igstTotal = BigDecimal.ZERO;
    @Column(nullable = false, precision = 17, scale = 2)
    private BigDecimal totalTax = BigDecimal.ZERO;
    @Column(nullable = false, precision = 7, scale = 2)
    private BigDecimal roundOff = BigDecimal.ZERO;
    @Column(nullable = false, precision = 17, scale = 2)
    private BigDecimal grandTotal = BigDecimal.ZERO;

    @Column(columnDefinition = "LONGTEXT")
    private String snapshotJson;
    @Column(name = "snapshot_sha256")
    private String snapshotSha256;
    private Long issuedBy;
    private Instant issuedAt;
    @Column(nullable = false, updatable = false)
    private Long createdBy;
    @Version
    private long version;

    @OneToMany(mappedBy = "quotationVersion", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("lineNo ASC")
    private List<QuotationItem> items = new ArrayList<>();

    @Transient
    private boolean lockedWhenLoaded;

    @PostLoad
    void rememberLockState() {
        lockedWhenLoaded = locked;
    }

    @PreUpdate
    @PreRemove
    void refuseChangesToIssuedVersions() {
        if (lockedWhenLoaded) {
            throw new IllegalStateException("Issued quotation version " + getId() + " is immutable");
        }
    }

    public boolean isLockedWhenLoaded() {
        return lockedWhenLoaded;
    }
}
