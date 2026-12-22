package com.textilequote.machine;

import com.textilequote.common.entity.TenantEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "machine_images")
@Getter
@Setter
public class MachineImage extends TenantEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "machine_id")
    private Machine machine;
    @Column(nullable = false)
    private Long fileId;
    private String caption;
    @Column(name = "is_primary", nullable = false)
    private boolean primary;
    @Column(nullable = false)
    private int displayOrder;
}
