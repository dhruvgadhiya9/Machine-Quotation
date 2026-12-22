# Implementation Status

_Last updated: Phase 2._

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

## In progress
- Phase 3 — Customer management.

## Pending
- Phases 4–10 (see `DEVELOPMENT_ROADMAP.md`).

## Known bugs / limitations
- Bean validation runs before method-security checks, so an unauthorised caller sending an invalid
  body receives 400 instead of 403 (no data is exposed).
- Rate limiter is in-memory (per instance).

## Build status
| Project | Build | Tests |
|---|---|---|
| Backend | ✅ `mvnw verify` | ✅ 25 tests (unit + Testcontainers MySQL integration) |
| Web | ✅ `npm run build` | ✅ 2 tests |
| Mobile | ✅ release APK of scaffold builds | template test |

## Next task
Phase 3: customers, contacts, addresses, duplicate prevention, search & filters, quotation history.
