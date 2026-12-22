package com.textilequote.tax;

import com.textilequote.common.entity.TenantEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/** A configurable GST slab of a company (rates are data, not code). */
@Entity
@Table(name = "tax_rates")
@Getter
@Setter
public class TaxRate extends TenantEntity {

    @Column(nullable = false)
    private String name;
    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal rate;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private GstClassification classification;
    private String description;
    @Column(nullable = false)
    private boolean active = true;
}
