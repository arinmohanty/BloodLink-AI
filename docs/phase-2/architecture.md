# BloodLink AI — System Architecture (Phase 2)

| Field | Value |
|---|---|
| Version | 1.0 · 13 June 2026 |
| Inputs | [PRD](../phase-1/PRD.md), [Feature Breakdown](../phase-1/feature-breakdown.md) |
| Companion docs | [database-design.md](database-design.md) · [api-design.md](api-design.md) · [ddl/schema.sql](ddl/schema.sql) |

---

## 1. Architectural Decisions (ADR Summary)

| # | Decision | Rationale | Rejected alternative |
|---|---|---|---|
| AD-1 | **Modular monolith** backend (Spring Boot 3) with enforced module boundaries | One deployable, one DB transaction boundary for inventory safety; team of 1–3; module seams allow later microservice extraction | Microservices — operational overhead unjustified at this scale; distributed transactions would complicate unit reservation |
| AD-2 | **Separate Python AI microservice** (FastAPI) | ML stack (Prophet/XGBoost/sklearn) is Python-native; independent scaling & deployment; enforces the "AI is advisory" boundary | ML in Java (DJL/Tribuo) — weaker ecosystem for Prophet-style forecasting |
| AD-3 | **AI is advisory and non-blocking** — core flows never await AI for correctness | Healthcare safety; AI downtime must not stop blood logistics | Synchronous AI in request path |
| AD-4 | **Single PostgreSQL** instance, two schemas: `core` (backend) and `ai` (predictions, vectors via pgvector) | One container locally; clean ownership split; pgvector gives the chatbot a vector store without extra infra | Separate vector DB (Qdrant/Pinecone) — extra moving part for v1 |
| AD-5 | **Nginx edge** in front of frontend + backend | TLS termination, static serving, `/api` reverse proxy, coarse rate limiting, hides AI service from public internet | Spring Cloud Gateway — overkill for one backend |
| AD-6 | **JWT access (15 min) + rotating refresh token (7 d, HTTP-only cookie)** | Stateless horizontal scaling; rotation-with-reuse-detection limits stolen-token blast radius | Server sessions — breaks statelessness |
| AD-7 | **WebSocket via STOMP** over Spring, JWT at handshake, tenant-scoped topics; React Query polling fallback | Live boards and alerts; graceful degradation | SSE — no client→server channel for ack flows |
| AD-8 | **Outbox pattern** for notifications | Notification rows commit atomically with business transactions; dispatcher retries failures | Fire-and-forget after commit — silent loss |
| AD-9 | **Optimistic locking (`@Version`)** on `blood_units` + transactional reservation | Prevents double-reservation without pessimistic lock contention | `SELECT FOR UPDATE` — risks lock pile-ups on hot groups |
| AD-10 | **Flyway** migrations; DDL in this phase becomes `V1__init.sql` | Schema as code, reproducible CI databases | Hibernate auto-DDL — non-deterministic, unsafe |

## 2. High-Level Architecture

```mermaid
flowchart TB
    subgraph Clients
        B[Browser SPA<br/>React + TS + Vite]
        M[Future Mobile Apps<br/>same REST + WS APIs]
    end

    subgraph Edge["Nginx Edge"]
        NG[Static SPA hosting<br/>TLS · /api proxy · rate limits]
    end

    subgraph Backend["Spring Boot 3 — Modular Monolith (Java 21)"]
        SEC[Security Filter Chain<br/>JWT · RBAC · Rate limit]
        API[REST Controllers /api/v1]
        WS[WebSocket Broker /ws<br/>STOMP topics]
        SVC[Domain Modules<br/>auth · donor · bloodbank · hospital<br/>request · emergency · campaign<br/>notification · analytics · audit]
        AIC[AI Client<br/>timeouts · circuit breaker · cache]
        OUT[Notification Dispatcher<br/>outbox poller]
        SCH[Schedulers<br/>expiry · reminders · forecast refresh]
    end

    subgraph AI["FastAPI AI Service (Python 3.12) — internal only"]
        AIAPI[/v1 endpoints/]
        M1[AI-1 Donor Matching]
        M2[AI-2 Demand Forecast<br/>Prophet + XGBoost]
        M3[AI-3 Shortage Forecast]
        M4[AI-4 Response Prediction]
        M5[AI-5 Campaign Generator]
        M6[AI-6 RAG Chatbot]
        REG[Model Registry<br/>versioned artifacts]
    end

    subgraph Data["PostgreSQL 16"]
        CORE[(schema: core)]
        AIDB[(schema: ai<br/>+ pgvector)]
    end

    subgraph Ext["External Channels (abstracted)"]
        MAIL[SMTP / MailHog]
        SMS[SMS Gateway / simulator]
        PUSH[Push Gateway / simulator]
    end

    B --> NG
    M -.-> NG
    NG --> SEC --> API --> SVC
    NG --> WS
    SVC --> CORE
    SVC --> AIC --> AIAPI
    AIAPI --> M1 & M2 & M3 & M4 & M5 & M6
    M1 & M2 & M3 & M4 & M5 & M6 --> REG
    AIAPI --> AIDB
    AIAPI -. read-only feature queries .-> CORE
    OUT --> MAIL & SMS & PUSH
    SVC --> OUT
    SCH --> SVC
    SVC --> WS
```

**Key boundaries**

- The AI service is **not exposed** through the edge; only the backend reaches it on the Docker network. All AI results reach users through backend endpoints, which adds authorization, caching, and audit.
- The AI service reads `core` tables **read-only** (feature extraction) and writes only to the `ai` schema. The backend never writes `ai` tables.
- The frontend talks to exactly two surfaces: `/api/v1/**` (REST) and `/ws` (STOMP).

## 3. Backend Low-Level Design

### 3.1 Module map (package-per-module)

```
com.bloodlink
├── common/          # shared kernel: errors, RFC7807, pagination, BloodGroup enum, geo utils
├── config/          # security, websocket, openapi, scheduling, ai-client config
├── auth/            # users, tokens, verification, RBAC
├── donor/           # donor profile, eligibility engine, donation history
├── bloodbank/       # tenant, collection, testing, inventory, camps
├── hospital/        # tenant, availability view
├── request/         # blood requests, status machine, reservations, fulfillment
├── emergency/       # operator console APIs, matching orchestration, alert waves
├── campaign/        # campaigns, recipients, tracking
├── notification/    # outbox, dispatcher, channels, user notifications
├── analytics/       # aggregate queries, dashboard DTOs, exports, insights feed
├── ai/              # AiClient (WebClient + Resilience4j), DTOs, fallback cache
└── audit/           # audit interceptor, security events, log query API
```

**Boundary rules** (enforced by ArchUnit tests in Phase 8):
1. Modules may depend on `common` and on other modules' **service interfaces only** — never on another module's repositories or entities.
2. Cross-module reads that span aggregates go through `analytics` (query-only) instead of entangling domain modules.
3. `audit` and `notification` are write-only sinks for other modules (event-style), so nothing depends on their internals.

### 3.2 Request status machine (module `request`)

```mermaid
stateDiagram-v2
    [*] --> PENDING : create (hospital / operator / public)
    PENDING --> APPROVED : bank approves
    PENDING --> REJECTED : bank rejects (reason)
    PENDING --> CANCELLED : requester cancels
    APPROVED --> PARTIALLY_FULFILLED : some units distributed
    APPROVED --> FULFILLED : all units distributed
    PARTIALLY_FULFILLED --> FULFILLED : remainder distributed
    APPROVED --> CANCELLED : requester cancels (releases reservations)
    PARTIALLY_FULFILLED --> CANCELLED : remainder cancelled
    FULFILLED --> [*]
```

Every transition writes `request_status_history` (actor, timestamp, note) — this powers SLA analytics and the tracking timeline. Illegal transitions throw `409 CONFLICT` with a problem-detail body.

### 3.3 Blood unit lifecycle (module `bloodbank` + `request`)

```mermaid
stateDiagram-v2
    [*] --> COLLECTED : collection recorded
    COLLECTED --> TESTING : sample sent
    TESTING --> AVAILABLE : all screens passed
    TESTING --> DISCARDED : failed screen (reason mandatory)
    AVAILABLE --> RESERVED : reserved for approved request (optimistic lock)
    RESERVED --> AVAILABLE : reservation released
    RESERVED --> DISTRIBUTED : issued to hospital
    AVAILABLE --> EXPIRED : nightly expiry job
    RESERVED --> EXPIRED : nightly expiry job (alert!)
    AVAILABLE --> DISCARDED : damage / recall
    DISTRIBUTED --> [*]
    EXPIRED --> [*]
    DISCARDED --> [*]
```

### 3.4 Core class diagram (domain layer)

```mermaid
classDiagram
    class User {
      +UUID id
      +String email
      +String passwordHash
      +Role role
      +UserStatus status
      +boolean emailVerified
    }
    class Donor {
      +UUID id
      +BloodGroup bloodGroup
      +LocalDate dateOfBirth
      +Point location
      +LocalDate lastDonationDate
      +boolean alertConsent
      +int alertRadiusKm
      +isEligibleOn(date) EligibilityResult
    }
    class BloodBank {
      +UUID id
      +String name
      +String licenseNumber
      +TenantStatus status
      +Point location
    }
    class Hospital {
      +UUID id
      +String name
      +TenantStatus status
      +Point location
    }
    class Donation {
      +UUID id
      +LocalDate donationDate
      +Component component
      +int volumeMl
    }
    class BloodUnit {
      +UUID id
      +String unitNumber
      +BloodGroup bloodGroup
      +Component component
      +UnitStatus status
      +LocalDate expiryDate
      +long version
      +reserve(requestId)
      +release()
      +distribute()
    }
    class BloodRequest {
      +UUID id
      +RequestOrigin origin
      +BloodGroup bloodGroup
      +Component component
      +int unitsRequested
      +int unitsFulfilled
      +Priority priority
      +RequestStatus status
      +Instant neededBy
      +transitionTo(status, actor)
    }
    class UnitReservation {
      +UUID id
      +ReservationStatus status
      +Instant reservedAt
    }
    class DonorAlert {
      +UUID id
      +int wave
      +AlertResponse response
      +Instant sentAt
      +Instant respondedAt
    }
    class Campaign {
      +UUID id
      +Channel channel
      +String content
      +CampaignStatus status
      +boolean aiGenerated
    }
    class Notification {
      +UUID id
      +String title
      +NotificationType type
      +boolean read
    }

    User "1" --> "0..1" Donor : profile
    BloodBank "1" --> "*" Donation : records
    Donor "1" --> "*" Donation : gives
    Donation "1" --> "0..1" BloodUnit : yields
    BloodBank "1" --> "*" BloodUnit : stocks
    Hospital "1" --> "*" BloodRequest : raises
    BloodRequest "1" --> "*" UnitReservation : reserves
    BloodUnit "1" --> "*" UnitReservation : reserved by
    BloodRequest "1" --> "*" DonorAlert : fans out
    Donor "1" --> "*" DonorAlert : receives
    BloodBank "1" --> "*" Campaign : runs
    User "1" --> "*" Notification : receives
```

## 4. Sequence Diagrams (six key flows)

### 4.1 Emergency request → AI donor matching → alert waves

```mermaid
sequenceDiagram
    autonumber
    actor H as Hospital Admin
    participant API as Backend (request)
    participant EM as emergency module
    participant AI as AI Service (AI-1 + AI-4)
    participant N as notification (outbox)
    actor D as Donors
    actor OP as Operator

    H->>API: POST /requests {priority: CRITICAL}
    API->>API: persist PENDING + history (tx)
    API->>N: outbox: notify operators + matching banks
    API-->>H: 201 + tracking id
    API->>EM: emergency event (async)
    EM->>AI: POST /v1/match {group, location, urgency}
    AI->>AI: filter compatible+eligible+consenting,<br/>score (distance, recency, response rate, AI-4 prob)
    AI-->>EM: ranked donors + per-factor breakdown (or timeout)
    alt AI unavailable
        EM->>EM: fallback: rule-only ranking (compatibility+distance+eligibility)
    end
    EM->>N: outbox: wave-1 alerts (top N)
    N-->>D: push/SMS/in-app alert
    D->>API: POST /alerts/{id}/respond {ACCEPT}
    API->>EM: tally responses (WebSocket → operator board)
    EM->>EM: timer T elapsed & accepts < needed?
    EM->>N: outbox: wave-2 alerts
    EM-->>OP: live board updates via /ws topic
```

### 4.2 Standard request fulfillment (approve → reserve → distribute)

```mermaid
sequenceDiagram
    autonumber
    actor BB as Blood Bank Admin
    participant API as Backend (request)
    participant INV as bloodbank inventory
    participant DB as PostgreSQL
    actor H as Hospital Admin

    BB->>API: POST /requests/{id}/approve {unitIds[]}
    API->>DB: BEGIN
    API->>INV: reserve units (status AVAILABLE→RESERVED, version check)
    alt version conflict (unit grabbed concurrently)
        DB-->>API: OptimisticLockException
        API-->>BB: 409 unit no longer available (re-pick FEFO suggestion)
    end
    API->>DB: request PENDING→APPROVED + history + audit + outbox row
    API->>DB: COMMIT
    API-->>BB: 200 reservation summary
    API-->>H: WS: request status APPROVED
    BB->>API: POST /requests/{id}/distribute {unitIds[], handover}
    API->>INV: RESERVED→DISTRIBUTED
    API->>API: unitsFulfilled += n; status→FULFILLED/PARTIALLY_FULFILLED
    API-->>H: WS: status update + notification
```

### 4.3 Login & refresh-token rotation with reuse detection

```mermaid
sequenceDiagram
    autonumber
    actor U as Client (SPA)
    participant A as auth module
    participant DB as PostgreSQL

    U->>A: POST /auth/login {email, password}
    A->>DB: verify user + BCrypt; check lockout
    A->>DB: insert refresh_token (family F, jti J1)
    A-->>U: access JWT (15m) + Set-Cookie refresh (HttpOnly, Secure, SameSite=Strict)
    Note over U: …15 minutes later…
    U->>A: POST /auth/refresh (cookie J1)
    A->>DB: J1 valid & unused → mark rotated, insert J2 (same family)
    A-->>U: new access JWT + cookie J2
    Note over U: attacker replays stolen J1
    U->>A: POST /auth/refresh (cookie J1)
    A->>DB: J1 already rotated → REUSE DETECTED
    A->>DB: revoke entire family F + security_event row
    A-->>U: 401 (forces re-login everywhere)
```

### 4.4 Blood unit lifecycle: collection → testing → inventory → expiry job

```mermaid
sequenceDiagram
    autonumber
    actor BB as Blood Bank Staff
    participant API as bloodbank module
    participant SCH as Expiry Scheduler (nightly)
    participant N as notification

    BB->>API: POST /collections {donorId, bagNo, component}
    API->>API: unit COLLECTED; donor.lastDonationDate = today
    BB->>API: POST /units/{id}/test-results {screens...}
    alt all screens pass
        API->>API: TESTING→AVAILABLE (expiry = collected + shelf life by component)
    else any screen fails
        API->>API: TESTING→DISCARDED (reason) + audit
    end
    SCH->>API: 02:00 daily run
    API->>API: AVAILABLE/RESERVED past expiry → EXPIRED
    API->>N: outbox: expiring-in-7-days digest + expired-while-reserved alerts
```

### 4.5 AI campaign generation & send

```mermaid
sequenceDiagram
    autonumber
    participant SH as AI-3 Shortage Forecast
    participant API as campaign module
    participant AI as AI Service (AI-5 + AI-4)
    actor BB as Blood Bank Admin
    participant N as notification dispatcher

    SH-->>API: alert: O− HIGH risk, 6 days to shortage
    BB->>API: POST /campaigns/generate {shortageAlertId, channel}
    API->>AI: POST /v1/campaigns/generate
    AI->>AI: draft copy (template+slots) +<br/>audience: compatible ∧ eligible ∧ in-radius ∧ AI-4 prob ≥ θ
    AI-->>API: draft {content, audienceQuery, rationale}
    API-->>BB: editable draft + audience preview (count, sample)
    BB->>API: POST /campaigns/{id}/schedule {sendAt}
    API->>N: outbox rows per recipient at sendAt
    N-->>N: send via channel adapter; record delivery
    Note over API: opens/clicks/registrations tracked → campaign analytics
```

### 4.6 Chatbot RAG flow

```mermaid
sequenceDiagram
    autonumber
    actor U as Any User
    participant API as backend /chat
    participant AI as AI Service (AI-6)
    participant V as pgvector (ai schema)

    U->>API: POST /chat/messages {conversationId, text}
    API->>API: authz + rate limit + PII scrub
    API->>AI: POST /v1/chat {text, history}
    AI->>AI: guardrail: diagnosis/out-of-scope? → safe refusal
    AI->>V: embed(query) → top-k chunks (cosine)
    AI->>AI: compose grounded answer + source refs
    AI-->>API: {answer, sources[], confidence}
    API-->>U: answer with cited KB sections
    API->>API: log conversation (scrubbed) for KB improvement
```

## 5. Deployment Diagram

```mermaid
flowchart LR
    subgraph Host["Docker Compose (local) / Railway / Render / AWS"]
        subgraph net["private network"]
            NG[nginx:alpine<br/>:80/:443]
            FE[frontend build<br/>static in nginx]
            BE[backend<br/>eclipse-temurin:21<br/>:8080]
            AIS[ai-service<br/>python:3.12-slim<br/>:8000]
            PG[(postgres:16<br/>+ pgvector<br/>:5432)]
            MH[mailhog<br/>:1025/:8025 dev only]
        end
    end
    WWW((Internet)) --> NG
    NG -->|/ static| FE
    NG -->|/api, /ws| BE
    BE --> PG
    BE -->|http internal| AIS
    AIS --> PG
    BE --> MH
```

- **Exposed ports**: only Nginx. Backend, AI service, and Postgres live on the private network.
- **Config**: 12-factor — all secrets/URLs via env vars; `.env.example` per service in `infra/`.
- **Volumes**: `pgdata` (database), `ai-models` (trained model artifacts).
- **Health**: `/actuator/health` (backend), `/health` (AI), `pg_isready`; Compose `depends_on: condition: service_healthy` ordering.

## 6. Edge / API Gateway Design (Nginx)

| Concern | Rule |
|---|---|
| Routing | `/` → SPA static; `/api/**` → backend:8080; `/ws` → backend (upgrade headers); AI service **unrouted** (internal) |
| TLS | Terminate at Nginx; HSTS in prod |
| Rate limiting (coarse) | `limit_req` zones: `/api/v1/auth/**` 10 r/m per IP; `/api/v1/public/**` 30 r/m per IP; global 100 r/s burst |
| Body size | 2 MB cap (json APIs), protects against payload abuse |
| Headers | adds `X-Request-Id` (correlation), `X-Forwarded-*`; strips server tokens |
| Caching | static assets immutable (hashed filenames); `/api` never cached |
| CORS | not needed same-origin in prod; backend allows configured dev origins (Vite :5173) |

Fine-grained, identity-aware rate limiting (per-user lockouts, login throttling) lives in the backend (Bucket4j) — the edge only does coarse IP-level protection.

## 7. Security Architecture (summary — full pass in Phase 8)

- **Filter chain**: request-id → CORS → rate-limit → JWT auth → authorization (`@PreAuthorize` from the PRD §5 matrix) → controller.
- **JWT**: RS256-signed (keypair via env), 15-min expiry, claims: `sub`, `role`, `tenantId`. Refresh in HTTP-only Secure cookie, rotation + family revocation (see 4.3).
- **Tenant isolation**: every tenant-scoped repository method filters by `tenantId` from the token, not from the request body; tested per role in the authz matrix suite.
- **Privacy**: donor phone/email never serialized into requester/operator-facing DTOs — contact is platform-mediated (notifications). Enforced at DTO level, not by filtering at the edge.
- **Input validation**: Bean Validation on every DTO; persistence exclusively through JPA parameter binding (no string-concatenated queries).
- **Audit**: write-path interceptor records actor, action, entity, before/after JSON into append-only `audit_logs`.

## 8. Observability & Operations

- Structured JSON logs (logstash encoder); `X-Request-Id` propagated SPA → Nginx → backend → AI service and stamped on every log line.
- Micrometer metrics exposed at `/actuator/prometheus` (scrape-ready, no Prometheus container required in v1).
- Schedulers (`@Scheduled`, ShedLock-guarded for future multi-instance): expiry job 02:00, eligibility reminders 08:00, forecast refresh 03:00 daily, outbox dispatcher every 5 s.
- Backups: nightly `pg_dump` via compose sidecar in prod profile (documented in Phase 9).

## 9. Scalability Path

| Pressure point | v1 design | Scale-out move (no redesign) |
|---|---|---|
| Read-heavy dashboards | Materialized views + indexes | Read replica; point `analytics` module at it |
| Backend CPU | Stateless JWT | Run N backend replicas behind Nginx upstream |
| WebSocket fan-out | In-memory simple broker | Switch STOMP relay to RabbitMQ (config change) |
| AI batch jobs | Nightly forecast refresh | Queue + worker pool inside AI service |
| Module extraction | ArchUnit-enforced seams | Lift module (e.g., `notification`) to its own service; interfaces already async/event-shaped |

---

*Companions: [database-design.md](database-design.md) (ER + index strategy), [ddl/schema.sql](ddl/schema.sql) (executable DDL), [api-design.md](api-design.md) (REST contract).*
