package com.textilequote.common.entity;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;

/**
 * Base class for every record owned by a company. {@code companyId} is set by services from the
 * authenticated user and is never updatable.
 */
@MappedSuperclass
public abstract class TenantEntity extends BaseEntity {

    @Column(name = "company_id", nullable = false, updatable = false)
    private Long companyId;

    public Long getCompanyId() {
        return companyId;
    }

    public void setCompanyId(Long companyId) {
        if (this.companyId != null && !this.companyId.equals(companyId)) {
            throw new IllegalStateException("company_id of a tenant record cannot change");
        }
        this.companyId = companyId;
    }
}
