package com.textilequote.company;

import com.textilequote.common.entity.BaseEntity;
import com.textilequote.common.entity.RecordStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "companies")
@Getter
@Setter
public class Company extends BaseEntity {

    @Column(nullable = false, length = 200)
    private String name;
    @Column(columnDefinition = "TEXT")
    private String registeredAddress;
    @Column(columnDefinition = "TEXT")
    private String officeAddress;
    private String gstin;
    private String pan;
    private String email;
    private String mobile;
    private String website;
    private String city;
    private String pincode;
    private String state;
    private String stateCode;
    @Column(nullable = false)
    private String country = "India";
    @Column(nullable = false)
    private String countryCode = "IN";
    @Column(nullable = false)
    private String defaultCurrency = "INR";
    private String bankName;
    private String accountHolder;
    private String accountNumber;
    private String ifsc;
    private String bankBranch;
    private String upiId;
    private String authorizedSignatory;
    private String signatoryDesignation;
    private Long logoFileId;
    private Long signatureFileId;
    private Long sealFileId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RecordStatus status = RecordStatus.ACTIVE;

    @Version
    private long version;
}
