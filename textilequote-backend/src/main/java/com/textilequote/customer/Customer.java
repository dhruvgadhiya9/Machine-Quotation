package com.textilequote.customer;

import com.textilequote.common.entity.RecordStatus;
import com.textilequote.common.entity.TenantEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "customers")
@Getter
@Setter
public class Customer extends TenantEntity {

    public enum Type { MANUFACTURER, TRADER, DEALER, EXPORTER, INSTITUTION, INDIVIDUAL, OTHER }

    @Column(nullable = false)
    private String customerCode;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Type customerType = Type.MANUFACTURER;
    @Column(nullable = false)
    private String companyName;
    private String contactPerson;
    private String mobile;
    private String alternateMobile;
    private String email;
    private String gstin;
    private String pan;
    @Column(nullable = false)
    private String country = "India";
    @Column(nullable = false)
    private String countryCode = "IN";
    private String state;
    private String stateCode;
    private String city;
    private String pincode;
    @Column(columnDefinition = "TEXT")
    private String notes;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RecordStatus status = RecordStatus.ACTIVE;
    @Column(updatable = false)
    private Long createdBy;

    @Version
    private long version;

    @OneToMany(mappedBy = "customer", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("primary DESC, id ASC")
    private List<CustomerContact> contacts = new ArrayList<>();

    @OneToMany(mappedBy = "customer", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("addressType ASC, defaultAddress DESC, id ASC")
    private List<CustomerAddress> addresses = new ArrayList<>();
}
