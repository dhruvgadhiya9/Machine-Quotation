# API Specification

Base path: `/api/v1`. The live OpenAPI document is served at `/api/v1/api-docs` and Swagger UI at
`/api/v1/swagger-ui.html` (disabled by default in staging/production, `SWAGGER_ENABLED=true` to enable).

## Conventions

* JSON, UTF-8. Authentication: `Authorization: Bearer <access token>`.
* Every response uses the envelope:

```json
{ "success": true, "data": { }, "message": null, "errors": null, "timestamp": "2026-01-01T10:00:00Z" }
```

* Errors: `success=false`, `message`, and `errors: [{ "field": "...", "message": "..." }]` for validation.
* Status codes: 200 OK, 201 Created, 204 No Content, 400 validation / business rule, 401 not
  authenticated, 403 missing permission, 404 not found (also for other tenants' ids), 409 conflict
  (duplicate, optimistic lock, invalid state transition), 413 file too large, 429 rate limited.
* Pagination: `?page=0&size=20&sort=createdAt,desc` → `data: { content, page, size, totalElements, totalPages }`.
  Sort properties are allow-listed per endpoint; `size` ≤ 100.

## Endpoints

| Module | Method & path | Permission |
|---|---|---|
| Auth | `POST /auth/register` | public |
| | `POST /auth/login`, `POST /auth/refresh`, `POST /auth/logout` | public (refresh token) |
| | `POST /auth/forgot-password`, `POST /auth/reset-password` | public |
| | `GET /auth/me` | authenticated |
| | `GET /auth/sessions`, `DELETE /auth/sessions/{id}` | authenticated (own sessions) |
| | `POST /auth/change-password` | authenticated |
| Company | `GET /company` | VIEW_COMPANY |
| | `PUT /company`, `POST /company/logo|signature|seal` | UPDATE_COMPANY |
| | `GET/PUT /company/settings` | VIEW_COMPANY / MANAGE_SETTINGS |
| Users | `GET /users`, `GET /users/{id}` | VIEW_USERS |
| | `POST /users` | CREATE_USERS |
| | `PUT /users/{id}` | UPDATE_USERS |
| | `POST /users/{id}/activate`, `POST /users/{id}/deactivate` | DEACTIVATE_USERS |
| Roles | `GET /roles`, `GET /permissions` | VIEW_USERS |
| | `POST /roles`, `PUT /roles/{id}`, `DELETE /roles/{id}` | MANAGE_ROLES |
| Files | `POST /files` (multipart), `GET /files/{id}`, `GET /files/{id}/url`, `GET /files/{id}/download` | authenticated, category-specific checks |
| | `GET /files/public/{id}?exp=&sig=` | signed URL |
| Customers | `GET /customers?q=&status=&type=&state=` | VIEW_CUSTOMERS |
| | `POST /customers` | CREATE_CUSTOMERS |
| | `GET /customers/{id}`, `GET /customers/{id}/quotations` | VIEW_CUSTOMERS |
| | `PUT /customers/{id}` | UPDATE_CUSTOMERS |
| | `POST /customers/{id}/activate|deactivate` | DEACTIVATE_CUSTOMERS |
| | `POST/PUT/DELETE /customers/{id}/contacts[/{contactId}]` | UPDATE_CUSTOMERS |
| | `POST/PUT/DELETE /customers/{id}/addresses[/{addressId}]` | UPDATE_CUSTOMERS |
| | `GET /customers/check-duplicate?mobile=&gstin=` | VIEW_CUSTOMERS |
| Tax rates | `GET /tax-rates` | VIEW_MACHINES |
| | `POST/PUT /tax-rates[/{id}]` | MANAGE_SETTINGS |
| Categories | `GET /machine-categories`, `GET /machine-categories/{id}` | VIEW_MACHINES |
| | `POST/PUT /machine-categories[/{id}]`, `POST .../{id}/activate|deactivate` | CREATE_MACHINES / UPDATE_MACHINES |
| Spec fields | `GET /machine-categories/{id}/fields` | VIEW_MACHINES |
| | `POST /machine-categories/{id}/fields`, `PUT/DELETE /specification-fields/{id}`, `PUT /machine-categories/{id}/fields/order` | UPDATE_MACHINES |
| Machines | `GET /machines?q=&categoryId=&brand=&status=`, `GET /machines/{id}`, `GET /machines/brands` | VIEW_MACHINES |
| | `POST /machines`, `POST /machines/{id}/duplicate` | CREATE_MACHINES |
| | `PUT /machines/{id}`, `POST /machines/{id}/activate|deactivate` | UPDATE_MACHINES |
| | `DELETE /machines/{id}` (only if never quoted) | DELETE_UNUSED_MACHINES |
| | `POST /machines/{id}/images`, `PUT /machines/{id}/images/order`, `POST /machines/{id}/images/{imageId}/primary`, `DELETE /machines/{id}/images/{imageId}` | UPDATE_MACHINES |
| | `POST /machines/{id}/documents`, `DELETE /machines/{id}/documents/{docId}` | UPDATE_MACHINES |
| Accessories | `GET /accessories?q=&machineId=`, `GET /accessories/{id}` | VIEW_MACHINES |
| | `POST /accessories` | CREATE_MACHINES |
| | `PUT /accessories/{id}`, `POST /accessories/{id}/image`, `POST .../activate|deactivate` | UPDATE_MACHINES |
| Quotations | `POST /quotations/calculate` | CREATE_QUOTATIONS or UPDATE_*_DRAFTS |
| | `GET /quotations?q=&status=&customerId=&from=&to=&createdBy=` | VIEW_ALL / VIEW_OWN_QUOTATIONS |
| | `POST /quotations` | CREATE_QUOTATIONS |
| | `GET /quotations/defaults?customerId=` | CREATE_QUOTATIONS |
| | `GET /quotations/{id}`, `GET /quotations/{id}/versions/{no}`, `GET /quotations/{id}/history` | VIEW_ALL / VIEW_OWN |
| | `PUT /quotations/{id}` (current draft) | UPDATE_OWN_DRAFTS / UPDATE_ALL_DRAFTS |
| | `POST /quotations/{id}/submit`, `/withdraw`, `/issue`, `/revise`, `/cancel` (reason) | see workflow |
| | `POST /quotations/{id}/status` (SENT, VIEWED, ACCEPTED, REJECTED, CANCELLED) | ISSUE_QUOTATIONS or owner |
| | `GET /quotations/{id}/pdf?version=&inline=` (stored issued PDF) | DOWNLOAD_QUOTATIONS |
| | `GET /quotations/{id}/preview` (draft with watermark, or the stored PDF), `GET /quotations/{id}/documents` | view |
| | `POST /quotations/{id}/share` `{versionNo?, days 1-30}`, `DELETE /quotations/{id}/share` | DOWNLOAD_QUOTATIONS |
| | `GET /public/quotation-documents/{token}` (no login; token hash stored; marks SENT as VIEWED) | public |
| | `GET /quotations/{id}/share-link` | DOWNLOAD_QUOTATIONS |
| Approvals | `GET /approvals?status=PENDING`, `POST /approvals/{id}/approve`, `POST /approvals/{id}/reject` | APPROVE_QUOTATIONS |
| | `GET /quotations/{id}/approvals` | VIEW_ALL / VIEW_OWN |
| | `GET /users/approvers` | CREATE_QUOTATIONS |
| Templates | `GET /quotation-templates`, `PUT /quotation-templates/{id}` | VIEW_COMPANY / MANAGE_SETTINGS |
| Reports | `GET /reports/dashboard` | VIEW_REPORTS or VIEW_OWN_QUOTATIONS |
| | `GET /reports/quotations|customers|machines|employees|discounts|gst?from=&to=` | VIEW_REPORTS |
| | `GET /reports/{type}/export?from=&to=` (CSV) | EXPORT_REPORTS |
| Audit | `GET /audit-logs?entityType=&entityId=&userId=` | VIEW_AUDIT_LOGS |

## Dashboard, reports and audit (Phase 8)
| Endpoint | Permission | Notes |
|---|---|---|
| `GET /dashboard?from&to&createdBy` | VIEW_ALL / VIEW_OWN_QUOTATIONS | own scope forced without VIEW_ALL; default last 30 days |
| `GET /reports/quotations?from&to&status&createdBy&customerId&page&size` | VIEW_REPORTS | register, current versions |
| `GET /reports/{sales,customers,machines,tax}` | VIEW_REPORTS | grouped per currency |
| `GET /reports/{type}/export` | VIEW_REPORTS + EXPORT_REPORTS | CSV, audited |
| `GET /audit-logs?entityType&entityId&userId&action&from&to`, `/audit-logs/entity-types`, `/audit-logs/export` | VIEW_AUDIT_LOGS (+ EXPORT_REPORTS for export) | |
