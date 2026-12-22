-- Phase 4: tax rates, machine categories, dynamic specification fields, machines, accessories

CREATE TABLE tax_rates (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    company_id     BIGINT       NOT NULL,
    name           VARCHAR(60)  NOT NULL,
    rate           DECIMAL(5, 2) NOT NULL,
    classification VARCHAR(20)  NOT NULL,
    description    VARCHAR(255),
    active         BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at     DATETIME(6)  NOT NULL,
    updated_at     DATETIME(6)  NOT NULL,
    CONSTRAINT uq_tax_rates_name UNIQUE (company_id, name),
    CONSTRAINT fk_tax_rates_company FOREIGN KEY (company_id) REFERENCES companies (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE machine_categories (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    company_id    BIGINT       NOT NULL,
    code          VARCHAR(40)  NOT NULL,
    name          VARCHAR(120) NOT NULL,
    description   VARCHAR(500),
    display_order INT          NOT NULL DEFAULT 0,
    status        VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    version       BIGINT       NOT NULL DEFAULT 0,
    created_at    DATETIME(6)  NOT NULL,
    updated_at    DATETIME(6)  NOT NULL,
    CONSTRAINT uq_machine_categories_code UNIQUE (company_id, code),
    CONSTRAINT uq_machine_categories_name UNIQUE (company_id, name),
    CONSTRAINT fk_machine_categories_company FOREIGN KEY (company_id) REFERENCES companies (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE specification_fields (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    company_id    BIGINT       NOT NULL,
    category_id   BIGINT       NOT NULL,
    field_key     VARCHAR(60)  NOT NULL,
    label         VARCHAR(120) NOT NULL,
    field_type    VARCHAR(20)  NOT NULL,
    unit          VARCHAR(30),
    required      BOOLEAN      NOT NULL DEFAULT FALSE,
    default_value VARCHAR(500),
    options_json  TEXT,
    display_order INT          NOT NULL DEFAULT 0,
    show_in_pdf   BOOLEAN      NOT NULL DEFAULT TRUE,
    active        BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    DATETIME(6)  NOT NULL,
    updated_at    DATETIME(6)  NOT NULL,
    CONSTRAINT uq_specification_fields_key UNIQUE (category_id, field_key),
    CONSTRAINT fk_specification_fields_category FOREIGN KEY (category_id) REFERENCES machine_categories (id),
    CONSTRAINT fk_specification_fields_company FOREIGN KEY (company_id) REFERENCES companies (id),
    INDEX idx_specification_fields_order (category_id, display_order)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE machines (
    id                     BIGINT AUTO_INCREMENT PRIMARY KEY,
    company_id             BIGINT         NOT NULL,
    machine_code           VARCHAR(40)    NOT NULL,
    name                   VARCHAR(200)   NOT NULL,
    category_id            BIGINT         NOT NULL,
    brand                  VARCHAR(100),
    manufacturer           VARCHAR(150),
    model_number           VARCHAR(100),
    description            TEXT,
    standard_price         DECIMAL(15, 2) NOT NULL,
    currency               VARCHAR(3)     NOT NULL DEFAULT 'INR',
    pricing_type           VARCHAR(20)    NOT NULL DEFAULT 'TAX_EXCLUSIVE',
    hsn_code               VARCHAR(10),
    gst_classification     VARCHAR(20)    NOT NULL DEFAULT 'TAXABLE',
    gst_rate               DECIMAL(5, 2)  NOT NULL DEFAULT 0,
    unit                   VARCHAR(20)    NOT NULL DEFAULT 'Nos',
    warranty_period        INT,
    warranty_unit          VARCHAR(10),
    default_payment_terms  TEXT,
    default_delivery_terms TEXT,
    status                 VARCHAR(20)    NOT NULL DEFAULT 'ACTIVE',
    created_by             BIGINT,
    version                BIGINT         NOT NULL DEFAULT 0,
    created_at             DATETIME(6)    NOT NULL,
    updated_at             DATETIME(6)    NOT NULL,
    CONSTRAINT uq_machines_code UNIQUE (company_id, machine_code),
    CONSTRAINT fk_machines_company FOREIGN KEY (company_id) REFERENCES companies (id),
    CONSTRAINT fk_machines_category FOREIGN KEY (category_id) REFERENCES machine_categories (id),
    CONSTRAINT fk_machines_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    INDEX idx_machines_category (company_id, category_id),
    INDEX idx_machines_brand (company_id, brand),
    INDEX idx_machines_name (company_id, name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE machine_specifications (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    company_id BIGINT      NOT NULL,
    machine_id BIGINT      NOT NULL,
    field_id   BIGINT      NOT NULL,
    value_text TEXT        NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT uq_machine_specifications UNIQUE (machine_id, field_id),
    CONSTRAINT fk_machine_specifications_machine FOREIGN KEY (machine_id) REFERENCES machines (id) ON DELETE CASCADE,
    CONSTRAINT fk_machine_specifications_field FOREIGN KEY (field_id) REFERENCES specification_fields (id),
    CONSTRAINT fk_machine_specifications_company FOREIGN KEY (company_id) REFERENCES companies (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE machine_images (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    company_id    BIGINT      NOT NULL,
    machine_id    BIGINT      NOT NULL,
    file_id       BIGINT      NOT NULL,
    caption       VARCHAR(200),
    is_primary    BOOLEAN     NOT NULL DEFAULT FALSE,
    display_order INT         NOT NULL DEFAULT 0,
    created_at    DATETIME(6) NOT NULL,
    updated_at    DATETIME(6) NOT NULL,
    CONSTRAINT fk_machine_images_machine FOREIGN KEY (machine_id) REFERENCES machines (id) ON DELETE CASCADE,
    CONSTRAINT fk_machine_images_file FOREIGN KEY (file_id) REFERENCES files (id),
    CONSTRAINT fk_machine_images_company FOREIGN KEY (company_id) REFERENCES companies (id),
    INDEX idx_machine_images_order (machine_id, display_order)
) ENGINE = InnoDB;

CREATE TABLE machine_documents (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    company_id    BIGINT       NOT NULL,
    machine_id    BIGINT       NOT NULL,
    file_id       BIGINT       NOT NULL,
    document_type VARCHAR(30)  NOT NULL,
    title         VARCHAR(200) NOT NULL,
    created_at    DATETIME(6)  NOT NULL,
    updated_at    DATETIME(6)  NOT NULL,
    CONSTRAINT fk_machine_documents_machine FOREIGN KEY (machine_id) REFERENCES machines (id) ON DELETE CASCADE,
    CONSTRAINT fk_machine_documents_file FOREIGN KEY (file_id) REFERENCES files (id),
    CONSTRAINT fk_machine_documents_company FOREIGN KEY (company_id) REFERENCES companies (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE accessories (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    company_id         BIGINT         NOT NULL,
    accessory_code     VARCHAR(40)    NOT NULL,
    name               VARCHAR(200)   NOT NULL,
    description        TEXT,
    image_file_id      BIGINT,
    standard_price     DECIMAL(15, 2) NOT NULL,
    currency           VARCHAR(3)     NOT NULL DEFAULT 'INR',
    pricing_type       VARCHAR(20)    NOT NULL DEFAULT 'TAX_EXCLUSIVE',
    unit               VARCHAR(20)    NOT NULL DEFAULT 'Nos',
    hsn_code           VARCHAR(10),
    gst_classification VARCHAR(20)    NOT NULL DEFAULT 'TAXABLE',
    gst_rate           DECIMAL(5, 2)  NOT NULL DEFAULT 0,
    status             VARCHAR(20)    NOT NULL DEFAULT 'ACTIVE',
    version            BIGINT         NOT NULL DEFAULT 0,
    created_at         DATETIME(6)    NOT NULL,
    updated_at         DATETIME(6)    NOT NULL,
    CONSTRAINT uq_accessories_code UNIQUE (company_id, accessory_code),
    CONSTRAINT fk_accessories_company FOREIGN KEY (company_id) REFERENCES companies (id),
    CONSTRAINT fk_accessories_image FOREIGN KEY (image_file_id) REFERENCES files (id),
    INDEX idx_accessories_name (company_id, name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE machine_accessories (
    machine_id   BIGINT NOT NULL,
    accessory_id BIGINT NOT NULL,
    PRIMARY KEY (machine_id, accessory_id),
    CONSTRAINT fk_machine_accessories_machine FOREIGN KEY (machine_id) REFERENCES machines (id) ON DELETE CASCADE,
    CONSTRAINT fk_machine_accessories_accessory FOREIGN KEY (accessory_id) REFERENCES accessories (id) ON DELETE CASCADE,
    INDEX idx_machine_accessories_accessory (accessory_id)
) ENGINE = InnoDB;
