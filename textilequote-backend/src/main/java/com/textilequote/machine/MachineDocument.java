package com.textilequote.machine;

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

@Entity
@Table(name = "machine_documents")
@Getter
@Setter
public class MachineDocument extends TenantEntity {

    public enum Type { BROCHURE, SPECIFICATION_SHEET, MANUAL, OTHER }

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "machine_id")
    private Machine machine;
    @Column(nullable = false)
    private Long fileId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Type documentType;
    @Column(nullable = false)
    private String title;
}
