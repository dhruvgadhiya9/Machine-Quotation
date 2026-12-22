package com.textilequote.machine;

import com.textilequote.common.entity.TenantEntity;
import com.textilequote.specification.SpecificationField;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "machine_specifications")
@Getter
@Setter
public class MachineSpecification extends TenantEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "machine_id")
    private Machine machine;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "field_id")
    private SpecificationField field;

    @Column(name = "value_text", nullable = false, columnDefinition = "TEXT")
    private String value;
}
