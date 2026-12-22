# Development Roadmap

Each phase is developed on its own `feature/*` branch created from `develop`, built and tested,
then merged back into `develop`.

| Phase | Branch | Scope |
|---|---|---|
| 1 | `feature/phase-1-foundation` | Docs, repository structure, backend/web/mobile skeletons, Docker, Flyway, OpenAPI, CI |
| 2 | `feature/phase-2-auth-company` | Registration, login, JWT, refresh, sessions, company profile, employees, roles, permissions, files |
| 3 | `feature/phase-3-customers` | Customers, contacts, addresses, search, filters, history |
| 4 | `feature/phase-4-machine-catalogue` | Categories, dynamic specifications, machines, images, documents, accessories, tax rates |
| 5 | `feature/phase-5-quotation-builder` | Pricing/GST engine, quotation drafts, builder UI |
| 6 | `feature/phase-6-approval-revision` | Numbering, statuses, approval, revisions, immutable snapshots |
| 7 | `feature/phase-7-pdf` | Three PDF templates, storage, download, preview, sharing |
| 8 | `feature/phase-8-dashboard-reports` | Dashboard, reports, CSV export, audit history |
| 9 | `feature/phase-9-mobile` | React Native app with full workflow, Android APK |
| 10 | `feature/phase-10-production-readiness` | E2E tests, security hardening, deployment docs |

## Design decisions

1. **Monorepo**: the three projects live side by side in one Git repository
   (`textilequote-backend`, `textilequote-web`, `textilequote-mobile`); each is self-contained and
   can be split into its own repository without changes.
2. **`ISSUED` status** added between `APPROVED` and `SENT` to represent a frozen, PDF-backed version
   that has not been shared yet.
3. **Quotation number** is assigned when the draft is created (sequence per company and year of the
   quotation date). Cancelled drafts leave gaps, which is acceptable for quotations (not tax invoices).
4. **One role per user**. Custom roles (the brief's `CUSTOM_ROLE`) are created by the owner with any
   permission set; the four named roles are seeded per company as system roles.
5. **Extra permissions** beyond the brief's examples: `MANAGE_ROLES`, `MANAGE_SETTINGS`, `VIEW_AUDIT_LOGS`.
   Categories, specification fields and accessories use the machine permissions.
6. **Document discount** applies to machine and accessory lines only, proportionally, before tax.
7. **Fixed item discount** is for the whole line, not per unit.
8. **Inclusive price with zero effective tax** (exempt line, export under LUT) is treated as net amount.
9. **Currency**: the quotation has one currency; prices are copied as entered, no FX conversion.
10. **Email**: password-reset mail uses SMTP when `MAIL_HOST` is configured; otherwise the reset link is
    written to the server log (development only).
11. **Exports**: CSV (UTF-8 with BOM so Excel opens it correctly).
12. **Push notifications** need a Firebase project (`google-services.json` / APNs key) owned by the
    company; the client hooks are documented, credentials must be provided before enabling.
13. **Permissions in JWT** are re-loaded from the database on every request (user, role, session
    check), so revocation and permission changes take effect immediately.

### Phase 7 decisions
- **One PDF layout, three variants.** `templates/pdf/quotation.html` renders all three template codes;
  the code switches the variant (standard / techno-commercial / export) and the company's template
  settings switch sections (images, specifications, bank, HSN, accent colour, footer). This keeps
  totals, tax and signature blocks identical across templates.
- **PDF is produced inside the issue transaction.** If rendering or storage fails, the quotation is
  not issued, so every issued version has exactly one stored PDF. A storage object written before a
  rolled-back transaction may remain orphaned in the bucket; it is never referenced.
- **Signature and seal images are left out of draft previews**, so a preview cannot pass as a signed
  document.
- **Share links** expose only the stored PDF, never quotation data or an API; the token is 256-bit
  random and only its SHA-256 is stored.

### Phase 8 decisions
- **Reports use each quotation's current version** and the quotation date for periods; revisions
  replace earlier figures rather than adding to them.
- **"Quoted" means issued to the customer** (issued, sent, viewed, accepted, rejected, expired);
  drafts, pending, approved-not-issued and cancelled quotations are counted but carry no value.
- **No currency conversion.** Values are grouped per currency; the trend chart and top customers
  use the primary currency (INR) only, as labelled.
