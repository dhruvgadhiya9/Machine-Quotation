package com.textilequote.specification;

import com.textilequote.common.entity.TenantEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * A specification field configured by an administrator for a machine category. Machines store one
 * validated value per field; no Java code or schema change is needed to add fields.
 */
@Entity
@Table(name = "specification_fields")
@Getter
@Setter
public class SpecificationField extends TenantEntity {

    public enum Type { TEXT, NUMBER, DECIMAL, DROPDOWN, BOOLEAN, TEXTAREA }

    @Column(nullable = false)
    private Long categoryId;
    @Column(nullable = false, updatable = false)
    private String fieldKey;
    @Column(nullable = false)
    private String label;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Type fieldType;
    private String unit;
    @Column(nullable = false)
    private boolean required;
    private String defaultValue;
    /** JSON array of allowed values for DROPDOWN fields. */
    @Column(columnDefinition = "TEXT")
    private String optionsJson;
    @Column(nullable = false)
    private int displayOrder;
    @Column(nullable = false)
    private boolean showInPdf = true;
    @Column(nullable = false)
    private boolean active = true;
}
