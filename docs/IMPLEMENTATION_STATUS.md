# Implementation Status

_Last updated: Phase 1._

## Completed
- Phase 1 — Foundation: documentation set, repository structure, Spring Boot backend skeleton
  (common API envelope, exception handling, base entities, OpenAPI, actuator health, Flyway,
  profiles), React web skeleton (theme, API client with token refresh, providers), React Native
  app scaffold, Docker Compose (MySQL, MinIO, backend, web), Nginx configs, GitHub Actions.

## In progress
- Phase 2 — Authentication & company.

## Pending
- Phases 3–10 (see `DEVELOPMENT_ROADMAP.md`).

## Known bugs
- None.

## Build status
| Project | Build | Tests |
|---|---|---|
| Backend | ✅ `mvnw verify` | ✅ 3 integration tests (Testcontainers MySQL) |
| Web | ✅ `npm run build` | ✅ 1 test |
| Mobile | scaffolded | template test |

## Next task
Phase 2: V1 migration (identity tables), JWT security, registration/login/refresh/logout, sessions,
password reset, company profile, employees, roles & permissions, file storage.
