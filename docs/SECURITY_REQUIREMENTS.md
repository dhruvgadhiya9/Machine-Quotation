# Security Requirements & Implementation

| Requirement | Implementation |
|---|---|
| HTTPS | Terminated at Nginx (`nginx/nginx.conf` template); HSTS header in production |
| Authentication | Stateless JWT access tokens (HS256, 15 min) carrying user id, company id and session id |
| Refresh tokens | 256-bit random, only the SHA-256 hash is stored (`user_sessions`), rotated on every refresh, 30-day expiry |
| Revocation | Logout / session revoke marks the session revoked; the JWT filter rejects tokens whose session is revoked or whose user is inactive |
| Password hashing | BCrypt (strength 12) |
| Password reset | Single-use, hashed, 30-minute token; all sessions revoked after reset; response never reveals whether an email exists |
| RBAC | Permissions are authorities; every endpoint has `@PreAuthorize`; ownership checks in services |
| Tenant isolation | `company_id` from the token only; all queries scoped by company; cross-tenant ids return 404 |
| Validation | Jakarta Bean Validation on every request DTO + service-level business validation |
| Rate limiting | In-memory fixed-window limiter on `/auth/**` per client IP (configurable) |
| Uploads | Size limits, extension allow-list, MIME sniffing of magic bytes, random storage keys, original names sanitised |
| File access | Private bucket; presigned URLs (S3) or HMAC-signed expiring URLs (local) — never permanent public URLs |
| SQL injection | JPA parameter binding only; no string-built SQL |
| XSS | React escapes output; Thymeleaf `th:text` escaping in PDFs; CSP & security headers |
| CSRF | Not applicable to the bearer-token API (no cookies); CSRF disabled deliberately |
| Audit | `audit_logs` records who did what to which entity, from which IP |
| Secrets | Only through environment variables; `.env.example` files committed, `.env` ignored |
| Optimistic locking | `@Version` on mutable aggregates; 409 on conflict |
