# TextileQuote

Quotation management SaaS for textile machinery dealers and distributors: machine catalogue with
dynamic specifications, customers, GST-aware quotation builder, approvals, immutable revisions and
professional PDF quotations — on web, Android and iOS.

| Project | Stack | Docs |
|---|---|---|
| [`textilequote-backend`](textilequote-backend) | Java 21, Spring Boot 3.5, MySQL 8, Flyway, S3 | [README](textilequote-backend/README.md) |
| [`textilequote-web`](textilequote-web) | React 19, TypeScript, Vite, Ant Design | [README](textilequote-web/README.md) |
| [`textilequote-mobile`](textilequote-mobile) | React Native (TypeScript) | [README](textilequote-mobile/README.md) |

Project documentation lives in [`docs/`](docs): BRD, architecture, database design, API
specification, quotation workflow, GST rules, security, roadmap and implementation status.

## Quick start (Docker)

```bash
cp .env.example .env          # set JWT_SECRET to a long random string
docker compose up -d --build
```

* Web app: http://localhost:8081
* API: http://localhost:8080/api/v1 — Swagger UI: http://localhost:8080/api/v1/swagger-ui.html
* MinIO console: http://localhost:9001

## Branches

- `main` – default branch
- `develop` – integration branch; features are merged here
- `production` – production releases (builds Docker images and the Android APK in CI)
- `feature/*` – one branch per feature/phase, created from `develop`
