# Implementation Status

_Last updated: Phase 9._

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

- **Phase 5 — Quotation builder & GST engine**: `PricingEngine` (BigDecimal, HALF_UP; intra-state
  CGST+SGST, inter-state IGST, export/SEZ with or without payment, unregistered supplier;
  inclusive/exclusive prices; exempt/nil/non-GST/zero-rated lines; percent/fixed item discounts;
  document discount allocated to goods lines with exact remainder; round off; HSN tax summary) with
  22 unit tests; amount in words (Indian lakh/crore system for INR). Flyway V4 (quotations,
  quotation_versions, quotation_items, quotation_item_specs, quotation_status_history,
  quotation_approvals, quotation_documents, quotation_templates). Server-side assembly copies
  catalogue data (names, catalogue prices, HSN, specs, warranty, images) into lines; `POST
  /quotations/calculate` gives a stateless preview identical to what is saved; drafts with
  `QT-YYYY-0001` numbering from the locked sequence table; optimistic locking; own/all
  visibility; immutable-version guards on the entities; quoted machines cannot be deleted;
  three PDF templates seeded per company. Web: 4-step builder (customer with inline creation,
  machine picker with suggested accessories, editable lines and specs, charges, pricing & terms,
  review) with live backend totals; quotation list with filters; quotation details with versions
  and history; customer quotation history.

- **Phase 6 — Workflow**: submit for approval (optional chosen approver, email notification after
  commit), withdraw, approve / reject with reason (nobody approves their own quotation; rejected
  quotations return to draft), issue rules (approval setting, approver may issue directly, creator
  may issue once approved), issue freezes the version with an immutable JSON snapshot + SHA-256
  (entity listeners refuse any later UPDATE/DELETE of an issued version or its items), sent /
  viewed / accepted / rejected (reason) / cancelled (reason), revisions V2, V3… copied from the
  latest version while older versions stay untouched, daily expiry job (and at start-up), full
  status history and approval history. Web: action bar driven by server-side permissions, approval
  dialogs, approvals inbox, version switcher and history timeline.

- **Phase 7 — PDFs**: Thymeleaf (XHTML) + openhtmltopdf with embedded Noto Sans (SIL OFL, renders ₹),
  one layout serving the three template codes (standard, detailed techno-commercial with per-machine
  specification sheets and images, export with LUT declaration), per-company template settings,
  Indian digit grouping, amount in words, HSN tax summary, bank details, signature and seal, page
  numbers and footer. Issued versions are rendered once from the frozen snapshot inside the issue
  transaction, stored as QUOTATION_PDF files with SHA-256 and served byte-identical afterwards
  (integrity checked on every read, never regenerated). Draft previews carry a DRAFT watermark and
  are not stored. Time-limited share links (random token, only its hash stored, 1–30 days, new link
  revokes the previous, revoke-all) whose first opening marks a sent quotation Viewed. Web: preview,
  issued documents card with download, hash and share dialog.

- **Phase 8 — Dashboard, reports, audit**: role-scoped dashboard (own figures for users without
  VIEW_ALL) with KPIs per currency (created, issued value, accepted value, win rate = accepted /
  (accepted + rejected + expired), open pipeline, pending approvals), status breakdown, 12-month
  trend chart with table view, expiring-in-7-days, recent, top customers and machines. Reports:
  quotation register (paged), sales team, customers, machines, GST summary by HSN and rate, all
  filterable by period, status and sales person, never summing across currencies; CSV export
  (UTF-8 BOM, formula-injection safe, audited). Audit history UI with user names, filters and
  CSV export.

- **Phase 9 — Mobile (React Native 0.89, Android)**: keychain-stored session with token refresh and
  configurable HTTPS server, dashboard, quotation list with filters, quotation detail with every
  workflow action gated by server-computed permissions, builder with live server-side calculation
  and per-line errors, approvals inbox, issued PDF open/share through expiring share links,
  customers (list, details, call/email, create with duplicate check), machine catalogue with
  specifications and camera/gallery photo upload, account and sign-out. Release APK built
  (`textilequote-mobile/android/app/build/outputs/apk/release/app-release.apk`, minSdk 24,
  targetSdk 37); release signing via TQ_UPLOAD_* variables, debug key fallback for test builds.

## In progress
- Phase 10 — End-to-end test, security hardening, deployment docs, final report.

## Pending
- Phase 10 (see `DEVELOPMENT_ROADMAP.md`).

## Known bugs / limitations
- Bean validation runs before method-security checks, so an unauthorised caller sending an invalid
  body receives 400 instead of 403 (no data is exposed).
- Rate limiter is in-memory (per instance).

## Build status
| Project | Build | Tests |
|---|---|---|
| Backend | ✅ `mvnw verify` | ✅ 77 tests (unit + Testcontainers MySQL integration) |
| Web | ✅ `npm run build` | ✅ 15 tests |
| Mobile | ✅ `gradlew assembleRelease` (APK 42 MB) | ✅ 6 Jest tests, `tsc` and ESLint clean |
| Mobile | ✅ release APK of scaffold builds | template test |

## Next task
Phase 10: end-to-end test, security review, deployment documentation, final report.
