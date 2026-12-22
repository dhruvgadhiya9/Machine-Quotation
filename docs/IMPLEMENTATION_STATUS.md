# Implementation Status

_Last updated: Phase 4._

## Completed
- **Phase 1 — Foundation**: documentation set, repository structure, backend/web/mobile skeletons,
  Docker Compose (MySQL, MinIO, backend, web), Nginx configs, GitHub Actions (CI, APK, Docker images).
- **Phase 2 — Authentication & company**
  - Backend: Flyway V1 (companies, settings, permissions, roles, users, sessions, reset tokens, files,
    audit logs, document sequences); company registration with owner + 4 seeded system roles;
    login / refresh (rotating) / logout / forgot & reset password / change password; JWT filter that
    re-checks session, user and company status on every request; session listing & revocation;
    employees CRUD with activation, admin password reset and owner protections; custom roles with
    configurable permissions; company profile with optimistic locking; branding uploads (logo,
    signature, seal); quotation settings; file storage (S3 / local) with magic-byte validation and
    signed URLs; audit log API; auth rate limiting; security headers & CORS.
  - Web: sign-in, company registration, forgot/reset password, responsive app layout with
    permission-filtered sidebar, employees & roles management, company profile & branding,
    quotation settings, my profile (change password, active sessions).

- **Phase 3 — Customers**: Flyway V2 (customers, contacts, addresses); customer CRUD with
  auto-generated codes (`CUST-00001`, sequence table), GSTIN uniqueness, possible-duplicate warning
  (same mobile / name) with explicit confirmation, PAN and state code derived from GSTIN, multiple
  contacts (one primary) and billing/shipping addresses (one default per type), search by name /
  mobile / GSTIN / code, filters, sorting, pagination, activation; web list, form, details with
  contacts and addresses. Customer quotation history is added with the quotation module (Phase 5).

- **Phase 4 — Machine catalogue**: Flyway V3 (tax_rates, machine_categories, specification_fields,
  machines, machine_specifications, machine_images, machine_documents, accessories,
  machine_accessories). Configurable GST rates (seeded 5/12/18/28%, nil, exempt); categories with
  sample seeds (knitting, weaving, embroidery with example fields; spinning, winding, dyeing,
  printing, processing, other); dynamic specification engine (text, number, decimal, dropdown,
  yes/no, long text; required, default, unit, order, show-in-PDF; values validated and normalised
  on the server; fields in use are deactivated instead of deleted and their type is locked);
  machines with auto codes, BigDecimal prices, inclusive/exclusive pricing, GST treatment, HSN,
  warranty, default terms, multiple images (primary, reorder), PDF brochures/documents,
  compatible accessories, duplicate, activate/deactivate, delete only when never quoted;
  accessories with images. Web: categories + field builder, catalogue list/filters, machine
  form with dynamic specification inputs, machine details with image/document management,
  accessories, GST rates in settings.

## In progress
- Phase 5 — Quotation builder and GST pricing engine.

## Pending
- Phases 6–10 (see `DEVELOPMENT_ROADMAP.md`).

## Known bugs / limitations
- Bean validation runs before method-security checks, so an unauthorised caller sending an invalid
  body receives 400 instead of 403 (no data is exposed).
- Rate limiter is in-memory (per instance).

## Build status
| Project | Build | Tests |
|---|---|---|
| Backend | ✅ `mvnw verify` | ✅ 38 tests (unit + Testcontainers MySQL integration) |
| Web | ✅ `npm run build` | ✅ 7 tests |
| Mobile | ✅ release APK of scaffold builds | template test |

## Next task
Phase 5: pricing engine, quotation drafts, builder UI, customer quotation history.
