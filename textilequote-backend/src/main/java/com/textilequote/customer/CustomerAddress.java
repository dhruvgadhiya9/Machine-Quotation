package com.textilequote.customer;

import com.textilequote.common.entity.TenantEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Entity
@Table(name = "customer_addresses")
@Getter
@Setter
public class CustomerAddress extends TenantEntity {

    public enum Type { BILLING, SHIPPING }

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id")
    private Customer customer;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Type addressType;
    private String label;
    @Column(nullable = false)
    private String line1;
    private String line2;
    private String city;
    private String state;
    private String stateCode;
    @Column(nullable = false)
    private String country = "India";
    @Column(nullable = false)
    private String countryCode = "IN";
    private String pincode;
    @Column(name = "is_default", nullable = false)
    private boolean defaultAddress;

    /** Single-string representation used in quotation snapshots. */
    public String formatted() {
        String cityLine = Stream.of(city, pincode).filter(Objects::nonNull).filter(s -> !s.isBlank())
                .collect(Collectors.joining(" - "));
        return Stream.of(line1, line2, cityLine, state, "IN".equals(countryCode) ? null : country)
                .filter(Objects::nonNull).filter(s -> !s.isBlank()).collect(Collectors.joining(", "));
    }
}
