package com.textilequote.machine;

import com.textilequote.accessory.Accessory;
import com.textilequote.common.entity.RecordStatus;
import com.textilequote.common.entity.TenantEntity;
import com.textilequote.machinecategory.MachineCategory;
import com.textilequote.tax.GstClassification;
import com.textilequote.tax.PricingType;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "machines")
@Getter
@Setter
public class Machine extends TenantEntity {

    public enum WarrantyUnit { MONTHS, YEARS }

    @Column(nullable = false)
    private String machineCode;
    @Column(nullable = false)
    private String name;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id")
    private MachineCategory category;
    private String brand;
    private String manufacturer;
    private String modelNumber;
    @Column(columnDefinition = "TEXT")
    private String description;
    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal standardPrice;
    @Column(nullable = false)
    private String currency = "INR";
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PricingType pricingType = PricingType.TAX_EXCLUSIVE;
    private String hsnCode;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private GstClassification gstClassification = GstClassification.TAXABLE;
    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal gstRate = BigDecimal.ZERO;
    @Column(nullable = false)
    private String unit = "Nos";
    private Integer warrantyPeriod;
    @Enumerated(EnumType.STRING)
    private WarrantyUnit warrantyUnit;
    @Column(columnDefinition = "TEXT")
    private String defaultPaymentTerms;
    @Column(columnDefinition = "TEXT")
    private String defaultDeliveryTerms;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RecordStatus status = RecordStatus.ACTIVE;
    @Column(updatable = false)
    private Long createdBy;
    @Version
    private long version;

    @OneToMany(mappedBy = "machine", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<MachineSpecification> specifications = new ArrayList<>();

    @OneToMany(mappedBy = "machine", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("displayOrder ASC, id ASC")
    private List<MachineImage> images = new ArrayList<>();

    @OneToMany(mappedBy = "machine", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<MachineDocument> documents = new ArrayList<>();

    @ManyToMany
    @JoinTable(name = "machine_accessories", joinColumns = @JoinColumn(name = "machine_id"),
            inverseJoinColumns = @JoinColumn(name = "accessory_id"))
    private Set<Accessory> accessories = new LinkedHashSet<>();

    public String warrantyText() {
        if (warrantyPeriod == null || warrantyUnit == null) {
            return null;
        }
        String unitText = warrantyUnit == WarrantyUnit.MONTHS ? "month" : "year";
        return warrantyPeriod + " " + unitText + (warrantyPeriod == 1 ? "" : "s");
    }
}
