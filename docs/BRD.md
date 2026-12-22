# TextileQuote — Business Requirements Document

## 1. Product

TextileQuote is a multi-company (multi-tenant) quotation management SaaS for **textile machinery
dealers and distributors**. It keeps a central machine catalogue, customer records, builds
professional GST-compliant quotations, renders them as PDF and lets sales staff share them.

Core workflow:

```
ADD MACHINE ONCE → ADD CUSTOMER → CREATE QUOTATION → SELECT CUSTOMER → SELECT MACHINES
→ CONFIGURE PRICING → CALCULATE GST → GENERATE PDF → SHARE WITH CUSTOMER
```

A salesperson never re-types machine specifications: they are copied from the catalogue.

## 2. Business rules (approved)

| Topic | Rule |
|---|---|
| Business type | Textile machinery dealer / distributor |
| Machines | Multiple categories, each with its own configurable specification fields |
| Users | Multiple employees per company, role + permission based |
| Platforms | Web (React), Android & iOS (React Native) |
| Market | India first; country/currency fields kept for international expansion |
| Currency | INR default; quotation currency configurable (export quotations) |
| Tax | Indian GST: CGST + SGST (intra-state), IGST (inter-state), exports/SEZ (with or without payment of IGST), exempt / nil-rated / non-GST |
| Catalogue price | Every machine has a standard price. Quotation selling price is editable and never changes the catalogue. Issued quotations keep their prices forever. |
| Accessories | Optional, own price & GST, linked to machines, independently quotable |
| Approval | Optional; driven by company setting + employee permissions |
| Numbering | `QT-<YEAR>-<0001>`, year from the quotation date, sequence per company per year |
| Storage | S3-compatible object storage (AWS S3 in production, MinIO / local disk in development) |
| Architecture | Modular monolith (no microservices) |

## 3. Functional scope

1. Company registration with owner account, company profile & branding (logo, signature, seal, bank details).
2. Authentication: login, logout, refresh tokens, revocation, session management, forgot / reset password.
3. Employees, roles (system + custom) and configurable permissions.
4. Customers with contacts, billing & shipping addresses, duplicate prevention, search, history.
5. Machine categories with a **dynamic specification engine** (TEXT, NUMBER, DECIMAL, DROPDOWN, BOOLEAN, TEXTAREA).
6. Machine catalogue: CRUD, duplicate, images (multiple / primary / order), documents (brochures, manuals …).
7. Accessories linked to machines.
8. Quotation builder (customer → machines → items → pricing → terms → preview → save/approve/issue).
9. Centralised backend pricing & GST engine (BigDecimal only).
10. Approval workflow, status management, immutable revisions.
11. PDF generation with three templates: `STANDARD_QUOTATION`, `DETAILED_TECHNICAL_QUOTATION`, `EXPORT_QUOTATION`.
12. Dashboard & reports with CSV export, audit history.
13. Mobile app with the full quotation workflow, camera / gallery / document upload, PDF viewing & sharing.

## 4. Out of scope

Accounting, invoicing, inventory, payments, CRM pipelines, customer portal (future), automated "viewed" tracking (future).

## 5. Decisions taken where the brief was ambiguous

All decisions are listed in [`DEVELOPMENT_ROADMAP.md`](DEVELOPMENT_ROADMAP.md#design-decisions).
