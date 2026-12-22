package com.textilequote.quotation;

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
@Table(name = "quotation_item_specs")
@Getter
@Setter
public class QuotationItemSpec extends TenantEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "item_id", updatable = false)
    private QuotationItem item;
    @Column(nullable = false)
    private String label;
    @Column(name = "value_text", nullable = false, columnDefinition = "TEXT")
    private String value;
    @Column(nullable = false)
    private int displayOrder;
}
