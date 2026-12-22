# Database Design (MySQL 8)

Conventions: `BIGINT AUTO_INCREMENT` primary keys, `DECIMAL(15,2)` money, `DECIMAL(5,2)` rates,
`DECIMAL(12,3)` quantities, `created_at` / `updated_at` `DATETIME(6)` (UTC), `utf8mb4`.
Every tenant-owned table has `company_id BIGINT NOT NULL` with a foreign key to `companies` and an
index starting with `company_id`. Schema is created exclusively by Flyway migrations in
`textilequote-backend/src/main/resources/db/migration`.

## Migrations

| Version | Content |
|---|---|
| V1 | companies, company_settings, permissions, roles, role_permissions, users, user_sessions, password_reset_tokens, files, audit_logs, document_sequences |
| V2 | customers, customer_contacts, customer_addresses |
| V3 | tax_rates, machine_categories, specification_fields, machines, machine_specifications, machine_images, machine_documents, accessories, machine_accessories |
| V4 | quotation_templates, quotations, quotation_versions, quotation_items, quotation_item_specs, quotation_status_history, quotation_documents, quotation_approvals |

## Tables

### Identity & company
* **companies** – profile, GSTIN, PAN, addresses, state/state code, country, currency, bank & UPI details, signatory, `logo_file_id`, `signature_file_id`, `seal_file_id`, status.
* **company_settings** – 1:1 with company: quotation prefix, starting sequence, default validity days, approval required, rounding, default template, default terms.
* **permissions** – global catalogue (`code` unique, module, description). Seeded by migration.
* **roles** – per company (`company_id`, `code` unique per company, `system_role` flag).
* **role_permissions** – role ↔ permission (composite PK).
* **users** – per company; `email` globally unique (login identifier); `role_id`; BCrypt `password_hash`; status.
* **user_sessions** – refresh token hash, device, IP, expiry, `revoked_at`, `last_used_at`.
* **password_reset_tokens** – token hash, expiry, used flag.
* **document_sequences** – `(company_id, seq_type, seq_year)` unique, `next_value`; locked `FOR UPDATE` to issue numbers.

### Customers
* **customers** – code (unique per company), type, names, phones, email, GSTIN (unique per company when present), PAN, country/state/state code/city/pincode, notes, status, `version`.
* **customer_contacts** – name, designation, phone, email, primary flag.
* **customer_addresses** – `address_type` BILLING/SHIPPING, label, lines, city, state, state code, country, pincode, default flag.

### Catalogue
* **tax_rates** – configurable GST slabs per company (name, rate, classification, active).
* **machine_categories** – name, code (unique per company), description, display order, status.
* **specification_fields** – category, label, `field_key` (unique per category), `field_type`, unit, required, default value, `options_json`, display order, `show_in_pdf`, active.
* **machines** – code (unique per company), name, category, brand, manufacturer, model, description, standard price, currency, pricing type, HSN, GST classification & rate, warranty, default terms, status, `version`.
* **machine_specifications** – machine × field value (validated against the field type).
* **machine_images** – file, primary flag, display order.
* **machine_documents** – file, document type, title.
* **accessories** – code, name, description, image file, price, currency, HSN, GST classification & rate, status.
* **machine_accessories** – machine ↔ accessory.

### Quotations
* **quotation_templates** – per company: code (`STANDARD_QUOTATION`, `DETAILED_TECHNICAL_QUOTATION`, `EXPORT_QUOTATION`), name, settings, default flag.
* **quotations** – header: number (unique per company), sequence year, status, customer, created by, current version no, cached totals for listing, `version` (optimistic lock).
* **quotation_versions** – one row per revision (`quotation_id`, `version_no` unique), customer & address snapshot, supply/tax treatment, discounts, terms, notes, totals, `locked`, `snapshot_json` (immutable issued snapshot), issued by/at.
* **quotation_items** – lines (MACHINE / ACCESSORY / CHARGE), catalogue references, copied descriptive data, quantity, prices, discount, tax classification, computed amounts.
* **quotation_item_specs** – specification values copied into the line.
* **quotation_documents** – generated PDFs: version, file, template, SHA-256, type (ISSUED / DRAFT_PREVIEW).
* **quotation_approvals** – version, submitted by, approver, status, comments, decided by/at.

### Cross-cutting
* **files** – storage key, original name, content type, size, SHA-256, category, uploaded by.
* **audit_logs** – user, entity type/id, action, JSON details, IP, timestamp.

Deletion policy: business records are deactivated, not deleted. Machines referenced by a quotation
cannot be deleted. Issued quotation versions are never updated.
