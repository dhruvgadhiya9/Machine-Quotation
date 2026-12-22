package com.textilequote.file;

import com.textilequote.common.entity.TenantEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** Metadata of an object in storage. Stored files are immutable; replacing means uploading a new one. */
@Entity
@Table(name = "files")
@Getter
@Setter
public class StoredFile extends TenantEntity {

    @Column(nullable = false, updatable = false)
    private String storageKey;
    @Column(nullable = false, updatable = false)
    private String originalName;
    @Column(nullable = false, updatable = false)
    private String contentType;
    @Column(nullable = false, updatable = false)
    private long sizeBytes;
    @Column(nullable = false, updatable = false)
    private String sha256;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private FileCategory category;
    @Column(updatable = false)
    private Long uploadedBy;
}
