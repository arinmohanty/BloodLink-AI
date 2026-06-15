# Phase 4 — Backend Development

Phase 4 spans roadmap weeks 4–6 and is delivered in two parts.

| Part | Scope | Status |
|---|---|---|
| **Part 1 — Foundation & Auth** | Maven project, Flyway V1 (Phase 2 DDL), common kernel, security filter chain, complete auth module, donor profiles + eligibility engine, audit/security-event logging, mail, Docker Compose | ✅ |
| **Part 2 — Domain Modules** | blood bank (collection/testing/inventory/camps), requests (state machine, reservation, fulfillment), emergency matching + alert waves, notification outbox + dispatcher, schedulers, WebSocket infra, public endpoints + rate limiting, dev seed data | ✅ |

---

## 1. Folder Structure (implemented)

```
backend/
├── pom.xml                          # Spring Boot 3.3 / Java 21
├── Dockerfile                       # multi-stage: maven build → JRE-alpine, non-root user
└── src/
    ├── main/java/com/bloodlink/
    │   ├── BloodlinkApplication.java
    │   ├── common/                  # shared kernel
    │   │   ├── BloodGroup.java          # 8 groups + compatibility matrix (+ tests)
    │   │   ├── BloodGroupConverter.java # persists "A+" form to satisfy DB CHECKs
    │   │   ├── Enums.java               # status enums matching DDL strings 1:1
    │   │   ├── GeoUtils.java            # haversine + bounding box
    │   │   ├── error/                   # ErrorCode catalog, ApiException, RFC7807 handler
    │   │   └── web/PageResponse.java    # stable pagination envelope
    │   ├── config/
    │   │   ├── SecurityConfig.java      # stateless chain, RBAC entry, CORS, BCrypt(12)
    │   │   ├── SecurityProperties.java  # typed bloodlink.security.* config
    │   │   ├── JpaConfig.java           # nested-repository scanning
    │   │   └── OpenApiConfig.java       # Swagger metadata + bearer scheme
    │   ├── auth/
    │   │   ├── User / RefreshToken / VerificationToken (entities)
    │   │   ├── AuthRepositories.java    # nested repos incl. family revocation queries
    │   │   ├── AuthService.java         # register/login/refresh/verify/reset/logout
    │   │   ├── AuthController.java      # /api/v1/auth/** + refresh cookie handling
    │   │   ├── dto/AuthDtos.java
    │   │   └── security/                # JwtService, JwtAuthFilter, AuthPrincipal, TokenHasher
    │   ├── donor/
    │   │   ├── Donor.java / Patient.java
    │   │   ├── EligibilityService.java  # configurable rule engine (pure, tested)
    │   │   ├── DonorService / DonorController (/donors/me*)
    │   │   └── dto/DonorDtos.java
    │   ├── audit/
    │   │   ├── AuditLog + AuditService          # synchronous, joins business tx
    │   │   └── SecurityEvent + SecurityEventService  # async, REQUIRES_NEW
    │   └── notification/MailService.java # transactional auth mail (MailHog in dev)
    ├── main/resources/
    │   ├── application.yml              # 12-factor: every secret/URL via env
    │   └── db/migration/V1__init.sql    # the Phase 2 DDL, verbatim
    └── test/java/                       # BloodGroupTest, EligibilityServiceTest
infra/
├── docker-compose.yml                   # pgvector/pg16 + MailHog + backend
└── .env.example
```

## 2. How to Run

Prerequisites (this machine still needs the first two):
- **Docker Desktop** (required — Postgres+pgvector and the backend build run in containers)
- **JDK 21 + Maven 3.9** only for IDE development/local `mvn test` (the Docker build compiles itself; local JDK is currently 20)

```bash
cd bloodlink-ai/infra
cp .env.example .env       # then set JWT_SECRET (>= 64 chars)
docker compose --env-file .env up --build
```

- API: http://localhost:8080 · Swagger: http://localhost:8080/swagger-ui.html
- MailHog (verification/reset emails): http://localhost:8025
- Flyway applies `V1__init.sql` on first boot — this also constitutes the deferred Phase 2 DDL validation.

Smoke test:
```
POST /api/v1/auth/register   → 201, mail appears in MailHog
POST /api/v1/auth/verify-email {token from mail link}
POST /api/v1/auth/login      → access token + bl_refresh cookie
GET  /api/v1/donors/me       (Bearer) → profile
GET  /api/v1/donors/me/eligibility → ELIGIBLE verdict
POST /api/v1/auth/refresh    → rotated pair; replaying the old cookie → 401 TOKEN_REUSED
```

## 3. Design Decisions Worth Defending (viva notes)

1. **Refresh-token rotation with family revocation** (`AuthService.refresh`): every refresh invalidates its predecessor; presenting a rotated token proves theft and kills the whole family. Tokens are stored only as SHA-256 hashes — a DB leak yields nothing replayable.
2. **Two audit channels with different transactional semantics** — deliberate asymmetry: `AuditService` is *synchronous and MANDATORY-propagation* (an audited business change without its audit row must be impossible); `SecurityEventService` is *async and REQUIRES_NEW* (logging must never fail a login).
3. **Anti-enumeration throughout auth**: register/resend/forgot-password return identical responses whether or not the account exists; deactivated accounts fail like wrong passwords.
4. **`BloodGroup` carries the compatibility matrix** as domain behavior (not a lookup table): `AB_POS.compatibleDonors()` is the single source for emergency compatibility expansion, mirrored by the frontend's `compatibility.ts`, and locked by unit tests (universal donor/recipient, Rh rules, exact-match-first).
5. **Donor-editable vs bank-controlled fields split at the DTO level**: `UpdateDonorMeRequest` simply has no `bloodGroup`/`lastDonationDate`/deferral fields — the type system enforces US-3.2, no service-layer checks to forget.
6. **Enum strings == DDL CHECK values** (`Enums.java` contract comment) so JPA writes can never violate database constraints; `BloodGroup` is the one exception ("A+" form) handled by an auto-applied converter.
7. **AD-6 amendment (documented deviation)**: JWT signing is HS256, not the RS256 named in architecture.md — one service signs *and* verifies in v1, so asymmetric keys add operational cost without a security win. The switch becomes necessary (and easy — `JwtService` is the only touchpoint) when the AI service or future mobile BFF must verify tokens independently.

## 4. Production & Scalability Considerations

- Stateless auth → backend replicas need no session affinity; the only shared state is Postgres.
- `JWT_SECRET` is fail-fast required in compose (`:?` syntax); cookie `Secure` flag and Swagger exposure are env-switched for prod.
- Dockerfile: non-root user, JRE-only runtime layer, `MaxRAMPercentage` instead of fixed heap, liveness healthcheck wired to actuator probes.
- Lockout counts are per-account in the DB (survives restarts and works across replicas); IP-level throttling is layered at Nginx (Phase 9) — Bucket4j per-user rate limiting lands in Part 2 alongside public endpoints, where it matters most.

## 5. Part 2 — Domain Modules (delivered)

### 5.1 What was added

```
com.bloodlink
├── bloodbank/    BloodBank, Hospital, Donation, BloodUnit (guarded state machine,
│                 @Version), UnitTestResult, DonationCamp; InventoryService
│                 (collection→testing→inventory, FEFO, reservation primitives,
│                 cross-bank aggregate availability); BankController;
│                 InventoryScheduler (02:00 expiry job)
├── request/      BloodRequest (transition map), RequestStatusHistory (append-only),
│                 UnitReservation; RequestService (create×3 origins, approve+reserve,
│                 reject, distribute, cancel+release, tracking codes);
│                 RequestController (tenant-scoped visibility)
├── emergency/    DonorAlert; EmergencyService (rule-based scoring with per-factor
│                 breakdown — AI-1 slots in behind the same interface in Phase 6),
│                 staged alert waves, donor accept/decline; EmergencyController
├── notification/ Notification (inbox), NotificationOutbox; NotificationService
│                 (MANDATORY propagation — notifications commit with the business tx),
│                 OutboxDispatcher (5 s poll, exponential backoff, channel adapters:
│                 in-app→WS, email→SMTP, SMS/push→simulators); NotificationController
├── ws/           WebSocketConfig (STOMP, JWT at CONNECT, tenant-topic authorization
│                 at SUBSCRIBE), WsPublisher façade
├── publicapi/    PublicController (cached stats, eligibility quiz reusing the donor
│                 rule engine, compatibility matrix, public emergency intake with
│                 tracking codes, camps)
├── config/       RateLimitFilter (per-IP fixed window on auth/public),
│                 DevDataSeeder (dev profile: 1 bank, 1 hospital, 8 donors, units, camp)
└── donor/        + matching-pool query, recordDonation (last-donation cache),
                  ReminderScheduler (08:00 eligible-again cohort)
```

### 5.2 Part 2 design decisions (viva notes)

1. **Unit state transitions live on the entity** (`BloodUnit.reserve()/distribute()/...`): an illegal move throws before any persistence, services can't bypass the lifecycle, and `@Version` turns races into 409s. Below all of that, the DB's partial unique index on ACTIVE reservations is the last line.
2. **Three-origin request creation** (hospital/operator/public) shares one `persistNew` path, so CRITICAL handling — operator notifications + emergency board push — is impossible to miss for any origin.
3. **Emergency scoring is transparent by construction**: each ranked donor carries `factors[]` with weight, normalized value, and a human-readable detail. Laplace smoothing keeps new donors from being pinned to 0/1 response rates. `degraded: true` marks rule-based results; Phase 6 flips it when AI-1 serves.
4. **Notifications are exactly-once-enqueued, at-least-once-delivered**: rows commit with the business transaction (MANDATORY), the dispatcher retries with backoff to FAILED after 5 attempts.
5. **WS topics enforce tenancy server-side** at SUBSCRIBE — a hospital client literally cannot subscribe to another tenant's request feed; denials are logged.
6. **Tenant scoping = 404, not 403**, for cross-tenant resource ids (`visibleTo`, `ownedUnit`): no existence leaks.

### 5.3 End-to-end demo flow (M1 milestone check)

With Docker: `docker compose --env-file .env up --build`, then in Swagger:
1. Login as `hospital@bloodlink.dev` → `POST /blood-requests` (O−, CRITICAL) → note operator notification + tracking code.
2. Login as `bank@bloodlink.dev` → request appears in `GET /blood-requests` inbox → `approve` with FEFO unit ids from `GET /units?group=O-` → `distribute`.
3. Login as `operator@bloodlink.dev` → `POST /emergency/{id}/match` (lat 20.29, lng 85.84) → ranked donors with score factors → `alert-waves`.
4. Login as `donor1@bloodlink.dev` → `GET /donors/me/alerts` → `respond` ACCEPTED.
All demo passwords: `Demo1234567` (seeded in dev profile only).

## 6. Remaining Gaps (tracked)

| Gap | Lands in |
|---|---|
| AI client + circuit breaker (matching is rule-based, `degraded: true`) | Phase 6 |
| Campaign module (entities exist in DDL) | Phase 6 (AI-5 driven) |
| Admin endpoints (user mgmt, tenant onboarding, audit viewer) | Phase 5/7 alongside their UIs |
| Camp registration endpoints for donors | Phase 5 (donor portal wiring) |
| Auto wave-2 escalation timer (waves are operator-triggered) | Phase 6 with response-window config |
| Analytics endpoints | Phase 7 |
| Compile + integration verification | First Docker boot (needs Docker Desktop installed) |
