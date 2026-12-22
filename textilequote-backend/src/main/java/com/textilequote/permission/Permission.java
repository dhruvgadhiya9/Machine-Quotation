package com.textilequote.permission;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;

/** Global permission catalogue, seeded by Flyway and read-only at runtime. */
@Entity
@Table(name = "permissions")
@Getter
public class Permission {

    @Id
    private Long id;
    private String code;
    private String module;
    private String description;
}
