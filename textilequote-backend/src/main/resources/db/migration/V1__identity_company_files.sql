-- Phase 2: companies, identity, sessions, files, audit, sequences

CREATE TABLE companies (
    id                    BIGINT AUTO_INCREMENT PRIMARY KEY,
    name                  VARCHAR(200) NOT NULL,
    registered_address    TEXT,
    office_address        TEXT,
    gstin                 VARCHAR(15),
    pan                   VARCHAR(10),
    email                 VARCHAR(190),
    mobile                VARCHAR(20),
    website               VARCHAR(255),
    city                  VARCHAR(100),
    pincode               VARCHAR(12),
    state                 VARCHAR(100),
    state_code            VARCHAR(2),
    country               VARCHAR(100) NOT NULL DEFAULT 'India',
    country_code          VARCHAR(2)      NOT NULL DEFAULT 'IN',
    default_currency      VARCHAR(3)      NOT NULL DEFAULT 'INR',
    bank_name             VARCHAR(150),
    account_holder        VARCHAR(150),
    account_number        VARCHAR(40),
    ifsc                  VARCHAR(11),
    bank_branch           VARCHAR(150),
    upi_id                VARCHAR(100),
    authorized_signatory  VARCHAR(150),
    signatory_designation VARCHAR(100),
    logo_file_id          BIGINT,
    signature_file_id     BIGINT,
    seal_file_id          BIGINT,
    status                VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    version               BIGINT       NOT NULL DEFAULT 0,
    created_at            DATETIME(6)  NOT NULL,
    updated_at            DATETIME(6)  NOT NULL
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE files (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    company_id    BIGINT       NOT NULL,
    storage_key   VARCHAR(500) NOT NULL,
    original_name VARCHAR(255) NOT NULL,
    content_type  VARCHAR(100) NOT NULL,
    size_bytes    BIGINT       NOT NULL,
    sha256        VARCHAR(64)     NOT NULL,
    category      VARCHAR(40)  NOT NULL,
    uploaded_by   BIGINT,
    created_at    DATETIME(6)  NOT NULL,
    updated_at    DATETIME(6)  NOT NULL,
    CONSTRAINT uq_files_storage_key UNIQUE (storage_key),
    CONSTRAINT fk_files_company FOREIGN KEY (company_id) REFERENCES companies (id),
    INDEX idx_files_company_category (company_id, category)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

ALTER TABLE companies
    ADD CONSTRAINT fk_companies_logo FOREIGN KEY (logo_file_id) REFERENCES files (id),
    ADD CONSTRAINT fk_companies_signature FOREIGN KEY (signature_file_id) REFERENCES files (id),
    ADD CONSTRAINT fk_companies_seal FOREIGN KEY (seal_file_id) REFERENCES files (id);

CREATE TABLE company_settings (
    id                         BIGINT AUTO_INCREMENT PRIMARY KEY,
    company_id                 BIGINT      NOT NULL,
    quotation_prefix           VARCHAR(10) NOT NULL DEFAULT 'QT',
    quotation_start_sequence   INT         NOT NULL DEFAULT 1,
    quotation_sequence_digits  INT         NOT NULL DEFAULT 4,
    default_validity_days      INT         NOT NULL DEFAULT 30,
    approval_required          BOOLEAN     NOT NULL DEFAULT FALSE,
    round_off_enabled          BOOLEAN     NOT NULL DEFAULT TRUE,
    default_template_code      VARCHAR(40) NOT NULL DEFAULT 'STANDARD_QUOTATION',
    default_payment_terms      TEXT,
    default_delivery_terms     TEXT,
    default_warranty_terms     TEXT,
    default_installation_terms TEXT,
    default_other_conditions   TEXT,
    version                    BIGINT      NOT NULL DEFAULT 0,
    created_at                 DATETIME(6) NOT NULL,
    updated_at                 DATETIME(6) NOT NULL,
    CONSTRAINT uq_company_settings_company UNIQUE (company_id),
    CONSTRAINT fk_company_settings_company FOREIGN KEY (company_id) REFERENCES companies (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE permissions (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    code        VARCHAR(60)  NOT NULL,
    module      VARCHAR(40)  NOT NULL,
    description VARCHAR(255) NOT NULL,
    CONSTRAINT uq_permissions_code UNIQUE (code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE roles (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    company_id  BIGINT       NOT NULL,
    code        VARCHAR(60)  NOT NULL,
    name        VARCHAR(100) NOT NULL,
    description VARCHAR(255),
    system_role BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at  DATETIME(6)  NOT NULL,
    updated_at  DATETIME(6)  NOT NULL,
    CONSTRAINT uq_roles_company_code UNIQUE (company_id, code),
    CONSTRAINT fk_roles_company FOREIGN KEY (company_id) REFERENCES companies (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE role_permissions (
    role_id       BIGINT NOT NULL,
    permission_id BIGINT NOT NULL,
    PRIMARY KEY (role_id, permission_id),
    CONSTRAINT fk_role_permissions_role FOREIGN KEY (role_id) REFERENCES roles (id) ON DELETE CASCADE,
    CONSTRAINT fk_role_permissions_permission FOREIGN KEY (permission_id) REFERENCES permissions (id)
) ENGINE = InnoDB;

CREATE TABLE users (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    company_id          BIGINT       NOT NULL,
    role_id             BIGINT       NOT NULL,
    full_name           VARCHAR(150) NOT NULL,
    email               VARCHAR(190) NOT NULL,
    mobile              VARCHAR(20),
    designation         VARCHAR(100),
    password_hash       VARCHAR(100) NOT NULL,
    status              VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    last_login_at       DATETIME(6),
    password_changed_at DATETIME(6),
    version             BIGINT       NOT NULL DEFAULT 0,
    created_at          DATETIME(6)  NOT NULL,
    updated_at          DATETIME(6)  NOT NULL,
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT fk_users_company FOREIGN KEY (company_id) REFERENCES companies (id),
    CONSTRAINT fk_users_role FOREIGN KEY (role_id) REFERENCES roles (id),
    INDEX idx_users_company_status (company_id, status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

ALTER TABLE files
    ADD CONSTRAINT fk_files_uploaded_by FOREIGN KEY (uploaded_by) REFERENCES users (id);

CREATE TABLE user_sessions (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    company_id         BIGINT      NOT NULL,
    user_id            BIGINT      NOT NULL,
    refresh_token_hash VARCHAR(64)    NOT NULL,
    device_info        VARCHAR(255),
    ip_address         VARCHAR(64),
    expires_at         DATETIME(6) NOT NULL,
    last_used_at       DATETIME(6),
    revoked_at         DATETIME(6),
    created_at         DATETIME(6) NOT NULL,
    updated_at         DATETIME(6) NOT NULL,
    CONSTRAINT uq_user_sessions_token UNIQUE (refresh_token_hash),
    CONSTRAINT fk_user_sessions_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_user_sessions_company FOREIGN KEY (company_id) REFERENCES companies (id),
    INDEX idx_user_sessions_user (user_id, revoked_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE password_reset_tokens (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id    BIGINT      NOT NULL,
    token_hash VARCHAR(64)    NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    used_at    DATETIME(6),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT uq_password_reset_token UNIQUE (token_hash),
    CONSTRAINT fk_password_reset_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE = InnoDB;

CREATE TABLE audit_logs (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    company_id  BIGINT      NOT NULL,
    user_id     BIGINT,
    entity_type VARCHAR(60) NOT NULL,
    entity_id   BIGINT,
    action      VARCHAR(60) NOT NULL,
    details     TEXT,
    ip_address  VARCHAR(64),
    created_at  DATETIME(6) NOT NULL,
    updated_at  DATETIME(6) NOT NULL,
    CONSTRAINT fk_audit_logs_company FOREIGN KEY (company_id) REFERENCES companies (id),
    INDEX idx_audit_entity (company_id, entity_type, entity_id),
    INDEX idx_audit_created (company_id, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE document_sequences (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    company_id BIGINT      NOT NULL,
    seq_type   VARCHAR(30) NOT NULL,
    seq_year   INT         NOT NULL,
    next_value BIGINT      NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT uq_document_sequences UNIQUE (company_id, seq_type, seq_year),
    CONSTRAINT fk_document_sequences_company FOREIGN KEY (company_id) REFERENCES companies (id)
) ENGINE = InnoDB;

INSERT INTO permissions (code, module, description) VALUES
    ('VIEW_COMPANY', 'COMPANY', 'View company profile and settings'),
    ('UPDATE_COMPANY', 'COMPANY', 'Update company profile and branding'),
    ('MANAGE_SETTINGS', 'COMPANY', 'Manage company settings, tax rates and templates'),
    ('VIEW_USERS', 'USERS', 'View employees and roles'),
    ('CREATE_USERS', 'USERS', 'Create employees'),
    ('UPDATE_USERS', 'USERS', 'Update employees'),
    ('DEACTIVATE_USERS', 'USERS', 'Activate or deactivate employees'),
    ('MANAGE_ROLES', 'USERS', 'Create and edit roles and their permissions'),
    ('VIEW_MACHINES', 'MACHINES', 'View machine catalogue, categories and accessories'),
    ('CREATE_MACHINES', 'MACHINES', 'Create machines, categories and accessories'),
    ('UPDATE_MACHINES', 'MACHINES', 'Update machines, categories, specification fields and accessories'),
    ('DELETE_UNUSED_MACHINES', 'MACHINES', 'Delete machines that were never quoted'),
    ('VIEW_CUSTOMERS', 'CUSTOMERS', 'View customers'),
    ('CREATE_CUSTOMERS', 'CUSTOMERS', 'Create customers'),
    ('UPDATE_CUSTOMERS', 'CUSTOMERS', 'Update customers, contacts and addresses'),
    ('DEACTIVATE_CUSTOMERS', 'CUSTOMERS', 'Activate or deactivate customers'),
    ('VIEW_ALL_QUOTATIONS', 'QUOTATIONS', 'View every quotation of the company'),
    ('VIEW_OWN_QUOTATIONS', 'QUOTATIONS', 'View own quotations'),
    ('CREATE_QUOTATIONS', 'QUOTATIONS', 'Create quotations'),
    ('UPDATE_OWN_DRAFTS', 'QUOTATIONS', 'Edit own draft quotations'),
    ('UPDATE_ALL_DRAFTS', 'QUOTATIONS', 'Edit any draft quotation'),
    ('APPROVE_QUOTATIONS', 'QUOTATIONS', 'Approve or reject quotations'),
    ('ISSUE_QUOTATIONS', 'QUOTATIONS', 'Issue quotations and update their status'),
    ('REVISE_QUOTATIONS', 'QUOTATIONS', 'Create revisions of issued quotations'),
    ('DOWNLOAD_QUOTATIONS', 'QUOTATIONS', 'Download and share quotation PDFs'),
    ('VIEW_REPORTS', 'REPORTS', 'View dashboard and reports'),
    ('EXPORT_REPORTS', 'REPORTS', 'Export reports'),
    ('VIEW_AUDIT_LOGS', 'REPORTS', 'View audit history');
