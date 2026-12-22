# System Architecture

## Overview

```
 ┌──────────────┐   ┌──────────────────┐
 │ React (Vite) │   │ React Native app │
 │  web client  │   │ Android / iOS    │
 └──────┬───────┘   └────────┬─────────┘
        │ HTTPS  /api/v1     │
        ▼                    ▼
 ┌──────────────────────────────────────┐
 │ Nginx (TLS, static web, reverse proxy)│
 └──────────────────┬───────────────────┘
                    ▼
 ┌──────────────────────────────────────┐
 │ Spring Boot modular monolith (Java 21)│
 │ auth · company · user · role ·        │
 │ customer · machine · accessory ·      │
 │ quotation · tax · approval · pdf ·    │
 │ file · report · audit · common        │
 └──────┬───────────────────────┬───────┘
        ▼                       ▼
   MySQL 8 (Flyway)     S3 / MinIO (files, PDFs)
```

## Backend

* **Package-by-feature** under `com.textilequote.*`. Each module owns its controller, service,
  repository, entities, DTOs and mapper. Modules talk to each other through services, never
  through another module's repository.
* `common` holds cross-cutting pieces: API envelope, exceptions, base entities, security context
  (`CurrentUser`), document sequence generator, money helpers.
* **Tenant isolation**: every tenant-owned table has `company_id`. The id is taken from the
  authenticated JWT principal (`CurrentUser.companyId()`); request bodies never carry it.
  Repositories expose `findByIdAndCompanyId`-style methods only, so a record of another tenant
  is indistinguishable from a missing record (HTTP 404).
* **Authorisation**: Spring method security (`@PreAuthorize("hasAuthority('X')")`) on every
  protected endpoint plus ownership checks in services (e.g. `VIEW_OWN_QUOTATIONS`).
* **Money**: `BigDecimal`, `DECIMAL(15,2)` columns, HALF_UP rounding at 2 decimals.
* **PDF**: Thymeleaf HTML templates rendered by OpenHTMLtoPDF (PDFBox, LGPL — commercially usable).
* **Files**: `StorageService` abstraction with an S3 implementation (AWS SDK v2, works with MinIO)
  and a local-disk implementation for development/tests. Metadata (`files` table) in MySQL.
  Access via presigned URLs (S3) or HMAC-signed short-lived URLs (local).
* **Migrations**: Flyway only (`src/main/resources/db/migration`). Hibernate `ddl-auto=validate`.

## Web

React + TypeScript + Vite, Ant Design, React Router, TanStack Query (server state), React Hook
Form + Zod (forms), Axios (single API client with token refresh interceptor).

## Mobile

React Native (TypeScript), React Navigation, React Hook Form + Zod, Axios, TanStack Query.
Tokens in the platform keystore (react-native-keychain). Pricing is always computed by the
backend (`POST /api/v1/quotations/calculate`) — no financial logic in the clients.

## Environments

| Profile | Purpose |
|---|---|
| `dev` | local Docker Compose MySQL + MinIO |
| `test` | Testcontainers MySQL, local storage in a temp dir |
| `staging` / `prod` | All secrets from environment variables, S3, HTTPS behind Nginx |
