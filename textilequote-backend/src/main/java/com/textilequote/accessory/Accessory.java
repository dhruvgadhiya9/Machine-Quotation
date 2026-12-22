package com.textilequote.accessory;

import com.textilequote.common.entity.RecordStatus;
import com.textilequote.common.entity.TenantEntity;
import com.textilequote.tax.GstClassification;
import com.textilequote.tax.PricingType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "accessories")
@Getter
@Setter
public class Accessory extends TenantEntity {

    @Column(nullable = false)
    private String accessoryCode;
    @Column(nullable = false)
    private String name;
    @Column(columnDefinition = "TEXT")
    private String description;
    private Long imageFileId;
    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal standardPrice;
    @Column(nullable = false)
    private String currency = "INR";
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PricingType pricingType = PricingType.TAX_EXCLUSIVE;
    @Column(nullable = false)
    private String unit = "Nos";
    private String hsnCode;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private GstClassification gstClassification = GstClassification.TAXABLE;
    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal gstRate = BigDecimal.ZERO;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RecordStatus status = RecordStatus.ACTIVE;
    @Version
    private long version;
}
