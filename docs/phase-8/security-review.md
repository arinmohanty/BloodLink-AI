# BloodLink AI — Security Review (Phase 8)

OWASP Top 10 (2021) assessed against the implemented controls, plus healthcare-
specific privacy concerns. Each item: the risk, BloodLink's control, and where it
lives in code.

---

## OWASP Top 10 (2021)

### A01 — Broken Access Control
**Controls**
- Stateless JWT with role claim; `@EnableMethodSecurity` + `@PreAuthorize` on every protected controller/method, derived from the PRD §5 matrix.
- **Tenant isolation by query, not post-check**: tenant-scoped reads filter by the `tenantId` from the *token*, never from the request body (`InventoryService.ownedUnit`, `RequestController.visibleTo`). A foreign resource is a **404, not 403** — no existence leak.
- WebSocket subscriptions are authorized server-side at `SUBSCRIBE`: a client cannot subscribe to another tenant's topic (`WebSocketConfig.authorizeSubscription`).
- **Regression guard**: `RbacMatrixTest` asserts 401/403/200 across roles and endpoints.

### A02 — Cryptographic Failures
- Passwords: **BCrypt strength 12** (`SecurityConfig.passwordEncoder`).
- Refresh & verification/reset tokens: only the **SHA-256 hash** is stored; the raw token exists only in the user's cookie/email (`TokenHasher`). A DB dump yields nothing replayable.
- Refresh cookie: `HttpOnly`, `Secure` (prod), `SameSite=Strict`, path-scoped to `/api/v1/auth`.
- Access token in the SPA lives in memory only (not `localStorage`) — not readable by injected scripts.
- JWT secret is fail-fast required in Compose (`:?`), ≥ 64 chars in prod.

### A03 — Injection
- **Exclusively** JPA/Spring Data parameter binding and named `@Query` parameters — no string-concatenated SQL anywhere (the native analytics queries use bound params / fixed SQL, no user interpolation).
- Bean Validation on every request DTO (lengths, regex, ranges, enum strictness) rejects malformed input at the edge; unknown enum values → 400, never a 500.
- Output is JSON via Jackson (contextual encoding); no server-rendered HTML to inject into.

### A04 — Insecure Design
- **AI is advisory and non-blocking by design** (AD-3): core blood workflows never depend on the AI service — a compromised/unavailable AI service cannot halt or corrupt blood logistics.
- Reservation safety is designed in depth: application optimistic lock **and** a DB partial-unique index (defense below the app).
- Append-only audit/security/history tables; the app DB role is **denied UPDATE/DELETE** on them (DDL grants).
- Donor contact is **structurally** unexposable: requester/operator-facing DTOs (`MatchedDonorDto`) carry no contact fields — privacy by data shape, not by filtering.

### A05 — Security Misconfiguration
- Secrets via environment only (12-factor); `.env` git-ignored; `.env.example` carries no real secrets.
- Swagger disabled in prod profile; stack traces never returned (`server.error.include-stacktrace: never`); generic 500 body with a correlation id only.
- Nginx adds `X-Content-Type-Options`, `X-Frame-Options: DENY`, `Referrer-Policy`; backend, AI service and Postgres are unpublished (internal network only).
- Containers run as non-root users; multi-stage images ship runtime-only layers.

### A06 — Vulnerable & Outdated Components
- Pinned versions across Maven (`pom.xml`), npm (`package.json`), and pip (`requirements.txt`).
- CI recommendation (Phase 9): `npm audit`, OWASP Dependency-Check (Maven), `pip-audit` as pipeline gates.

### A07 — Identification & Authentication Failures
- **Account lockout**: 5 failed logins → 15-min lock + email notice (`AuthService.registerFailedAttempt`).
- **Refresh-token rotation with reuse detection**: replaying a rotated token revokes the whole family and logs a `TOKEN_REUSE` security event (`AuthService.refresh`).
- **Anti-enumeration**: register / resend / forgot-password return identical responses regardless of account existence; deactivated accounts fail like a wrong password.
- Rate limiting on auth + public endpoints (per-IP `RateLimitFilter`, plus coarse Nginx limits); password policy enforced by regex (≥10, upper/lower/digit).
- Email verification gates login (`UNVERIFIED` cannot authenticate).

### A08 — Software & Data Integrity Failures
- Flyway versioned migrations are the single source of schema truth (no Hibernate auto-DDL in any environment).
- **Transactional outbox** for notifications: messages commit atomically with the business change, then dispatch with retry — no lost or ghost notifications.
- Audit rows are written **synchronously within** the business transaction (MANDATORY propagation): an audited action without its audit record is impossible.

### A09 — Security Logging & Monitoring Failures
- Dedicated append-only `security_events` (login success/failure, lockout, token reuse, access denied, password reset, logout) and `audit_logs` (every state change with before/after JSON, actor, IP, correlation id).
- Structured JSON logs with an `X-Request-Id` propagated SPA → Nginx → backend → AI service.
- Actuator health/metrics exposed for monitoring; circuit-breaker state is a health indicator.

### A10 — Server-Side Request Forgery (SSRF)
- The only outbound call is to a **fixed, configured** internal URL (the AI service `base-url`); no user-supplied URL is ever fetched. The AI service itself takes no URL inputs.

---

## Healthcare / Privacy-Specific

| Concern | Control |
|---|---|
| Donor contact exposure | Platform-mediated contact only; contact fields absent from requester/operator DTOs; tested at the DTO layer |
| Consent | `alert_consent` flag respected in the matching pool query and reminder scheduler; declining alerts is penalty-free |
| Data minimization on public surfaces | Public tracking returns status only (no parties/internals); public stats are aggregate + cached |
| Chatbot safety | Hard guardrail refuses diagnosis/treatment questions before retrieval; answers are extractive from a curated KB (cannot hallucinate clinical advice); conversation logs PII-scrubbed |
| Auditability | Every clinical-adjacent action (collection, testing, reservation, distribution, discard) is audited with before/after state |

## Findings & Status

| Severity | Finding | Status |
|---|---|---|
| — | No critical or high findings in design review | — |
| Low | In-memory rate-limit counters are per-instance | Accepted for v1; Redis-backed Bucket4j noted for multi-instance (drop-in at `RateLimitFilter`) |
| Low | 2FA (TOTP) for admin roles not implemented | Tracked as stretch (E1-F13) |
| Info | Audit log tamper-evidence (hash chain) | Optional hardening noted for a future phase |

## Sign-off

The design satisfies OWASP Top 10 (2021) controls and the healthcare privacy
requirements. The remaining gate is **executing** the authorization and auth test
suites (`RbacMatrixTest`, the refresh-rotation path) under Maven + Docker in CI —
the controls are implemented; this verifies them at runtime.
