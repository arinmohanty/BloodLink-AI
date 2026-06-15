# BloodLink AI — REST API Design (Phase 2)

The contract between frontend and backend, and between backend and AI service. Springdoc generates the live OpenAPI 3 spec from code in Phase 4; this document is the source of truth the code must satisfy.

---

## 1. Conventions

| Concern | Convention |
|---|---|
| Base path | `/api/v1` (URI versioning; v2 additive, never breaking) |
| Auth | `Authorization: Bearer <access JWT>`; refresh via HTTP-only cookie on `/auth/refresh` |
| IDs | UUID in paths: `/donors/{donorId}` |
| Naming | plural kebab-case resources; verbs only for true actions (`/approve`, `/respond`) |
| Pagination | `?page=0&size=20&sort=createdAt,desc` → wrapped `Page` response (`content`, `page`, `size`, `totalElements`, `totalPages`) |
| Filtering | documented query params per endpoint; unknown params ignored |
| Time | ISO-8601 UTC (`2026-06-13T10:15:00Z`); calendar dates as `yyyy-MM-dd` |
| Errors | RFC 7807 `application/problem+json` (see §2) |
| Idempotency | `POST /blood-requests` accepts optional `Idempotency-Key` header (dedupe window 24 h) |
| Correlation | `X-Request-Id` accepted/generated, echoed in responses and problem bodies |
| Rate limits | per §6 of [architecture.md](architecture.md) + per-user Bucket4j on auth/public/chat endpoints; `429` with `Retry-After` |

## 2. Error Model (RFC 7807)

```json
{
  "type": "https://bloodlink.ai/errors/unit-conflict",
  "title": "Unit no longer available",
  "status": 409,
  "detail": "Unit BB-2026-001234 was reserved by another request 2s ago.",
  "instance": "/api/v1/blood-requests/8f.../approve",
  "requestId": "c1d4-...",
  "code": "UNIT_CONFLICT",
  "errors": [ { "field": "unitIds[2]", "message": "no longer AVAILABLE" } ]
}
```

**Canonical error codes**

| HTTP | `code` | When |
|---|---|---|
| 400 | `VALIDATION_FAILED` | Bean Validation failure (`errors[]` populated per field) |
| 401 | `INVALID_CREDENTIALS` / `TOKEN_EXPIRED` / `TOKEN_REUSED` | authn failures |
| 403 | `ACCESS_DENIED` | role/tenant rule violated (also → `security_events`) |
| 404 | `RESOURCE_NOT_FOUND` | id not found *or not visible to this tenant* (no existence leak) |
| 409 | `ILLEGAL_TRANSITION` / `UNIT_CONFLICT` / `DUPLICATE_RESOURCE` | state machine / optimistic-lock / unique conflicts |
| 422 | `BUSINESS_RULE_VIOLATION` | e.g., donor not eligible, request over unit cap |
| 429 | `RATE_LIMITED` | with `Retry-After` |
| 503 | `AI_UNAVAILABLE` | AI feature endpoints when circuit open (core endpoints never return this) |

## 3. Endpoint Catalog

Role keys: **SA** Super Admin · **BB** Blood Bank Admin · **HA** Hospital Admin · **DO** Donor · **PA** Patient · **EO** Emergency Operator · **PUB** unauthenticated.

### 3.1 Auth (`/auth`)

| Method & Path | Roles | Purpose |
|---|---|---|
| `POST /auth/register` | PUB | Self-serve donor/patient registration |
| `POST /auth/login` | PUB | Issue access JWT + refresh cookie |
| `POST /auth/refresh` | cookie | Rotate refresh, new access token |
| `POST /auth/logout` | any | Revoke refresh family |
| `POST /auth/verify-email` | PUB | Consume verification token |
| `POST /auth/resend-verification` | PUB | Re-send (rate-limited) |
| `POST /auth/forgot-password` | PUB | Send reset token (uniform response, no enumeration) |
| `POST /auth/reset-password` | PUB | Consume reset token, kill sessions |
| `GET /auth/me` | any | Current principal + role + tenant |

### 3.2 Public (`/public`) — unauthenticated, rate-limited, CAPTCHA where marked

| Method & Path | Purpose |
|---|---|
| `GET /public/stats` | Landing-page live stats (cached 60 s) |
| `POST /public/eligibility-check` | Anonymous eligibility quiz → verdict |
| `GET /public/compatibility` | Compatibility matrix data |
| `POST /public/emergency-requests` 🤖CAPTCHA | Public emergency request → returns `trackingCode` |
| `GET /public/requests/{trackingCode}` | Public status tracking (sanitized view) |
| `GET /public/camps?city=` | Published upcoming camps |
| `GET /public/blog`, `GET /public/blog/{slug}` | Blog content |

### 3.3 Donors (`/donors`)

| Method & Path | Roles | Purpose |
|---|---|---|
| `GET /donors/me` · `PUT /donors/me` | DO | Own profile (blood group immutable here) |
| `GET /donors/me/eligibility` | DO | Computed verdict + next eligible date + reasons |
| `GET /donors/me/donations` | DO | Donation history (paged) |
| `GET /donors/me/alerts` | DO | Emergency alerts inbox |
| `POST /donors/me/alerts/{alertId}/respond` | DO | `{response: ACCEPTED\|DECLINED, declineReason?}` |
| `GET /donors/me/camps?radiusKm=` | DO | Nearby published camps sorted by distance |
| `POST /donors/me/camps/{campId}/register` | DO | Register interest |
| `GET /donors` | BB, SA | Search/filter donors (BB: registered with own bank; SA: read-only global). **DTO excludes contact details for non-owning banks** |
| `POST /donors` | BB | Register walk-in donor (creates user + profile) |
| `GET /donors/{id}` | BB, SA | Detail (scoped) |
| `PUT /donors/{id}/medical` | BB | Verify blood group, set deferrals |

### 3.4 Blood banks (`/blood-banks`) & inventory

| Method & Path | Roles | Purpose |
|---|---|---|
| `GET /blood-banks` / `GET /blood-banks/{id}` | SA, HA, EO | Directory (sanitized for HA/EO) |
| `POST /blood-banks` · `PUT /blood-banks/{id}` · `POST /blood-banks/{id}/verify` | SA | Onboarding & verification |
| `PUT /blood-banks/me` | BB | Own profile |
| `POST /collections` | BB | Record donation + create unit (`COLLECTED`) |
| `POST /units/{unitId}/test-results` | BB | Submit screen results; all-pass → `AVAILABLE` + expiry set; any fail → `DISCARDED` |
| `GET /units?group=&component=&status=&expiringInDays=&sort=fefo` | BB | Unit inventory (own bank, paged, FEFO default) |
| `POST /units/{unitId}/discard` | BB | `{reason}` (mandatory) |
| `GET /inventory/summary` | BB | Own-bank rollup (powers dashboard) |
| `GET /inventory/availability?group=&component=&lat=&lng=&radiusKm=` | HA, EO | **Cross-bank aggregate** availability (counts per bank, no unit serials) |
| `GET /inventory/thresholds` · `PUT /inventory/thresholds` | BB | Min-stock config |
| `GET /camps` · `POST /camps` · `PUT /camps/{id}` · `POST /camps/{id}/publish` | BB | Camp management |
| `GET /camps/{id}/registrations` | BB | Registered donors + attendance marking |

### 3.5 Blood requests (`/blood-requests`)

| Method & Path | Roles | Purpose |
|---|---|---|
| `POST /blood-requests` | HA, EO | Create request (CRITICAL auto-triggers emergency pipeline) |
| `GET /blood-requests` | HA (own), BB (assigned/nearby), EO (all open), SA | Scoped list with filters `status, priority, group, from, to` |
| `GET /blood-requests/{id}` | scoped | Detail incl. status timeline |
| `POST /blood-requests/{id}/approve` | BB | `{unitIds[]}` → transactional reservation (409 on conflict) |
| `POST /blood-requests/{id}/reject` | BB | `{reason}` |
| `POST /blood-requests/{id}/distribute` | BB | `{unitIds[], handoverNote}` → `DISTRIBUTED`, fulfillment math |
| `POST /blood-requests/{id}/cancel` | HA, EO (own) | Releases active reservations |
| `GET /blood-requests/{id}/suggested-banks` | HA, EO | Banks ranked by stock + distance |
| `GET /blood-requests/{id}/compatibility-options` | BB, EO | Compatible-group fallback order with live stock counts |

### 3.6 Emergency (`/emergency`)

| Method & Path | Roles | Purpose |
|---|---|---|
| `GET /emergency/board` | EO, SA | Open emergencies grouped by stage (also via WS topic) |
| `POST /emergency/{requestId}/match` | EO, BB, HA | Run AI-1 → ranked donors with factor breakdown (fallback: rule-only, flagged `degraded: true`) |
| `POST /emergency/{requestId}/alert-waves` | EO | `{waveSize, responseWindowMinutes, autoEscalate}` → fan out wave 1 |
| `GET /emergency/{requestId}/alerts` | EO | Live response tally per wave |
| `POST /emergency/{requestId}/escalate` | EO | Widen radius / notify admins |

### 3.7 Campaigns (`/campaigns`)

| Method & Path | Roles | Purpose |
|---|---|---|
| `POST /campaigns/generate` | BB | `{shortageAlertId?, bloodGroup, channel}` → AI-5 draft + audience preview |
| `POST /campaigns` · `PUT /campaigns/{id}` | BB | Create/edit draft |
| `POST /campaigns/{id}/schedule` | BB | `{sendAt}` → outbox rows at send time |
| `POST /campaigns/{id}/cancel` | BB | Before/while sending |
| `GET /campaigns` · `GET /campaigns/{id}` | BB (own), SA (all) | List/detail with funnel metrics |
| `GET /campaigns/{id}/recipients` | BB | Per-recipient tracking (paged) |
| `GET /track/email/open/{recipientId}.gif` · `GET /track/click/{recipientId}?to=` | PUB | Open/click tracking endpoints |

### 3.8 AI features (`/ai`) — backend façade over FastAPI (never direct)

| Method & Path | Roles | Purpose |
|---|---|---|
| `GET /ai/forecasts?scope=bank\|region&group=&horizon=` | BB, HA, SA | Demand forecast series + confidence band |
| `GET /ai/forecasts/accuracy` | SA, BB | Prophet vs XGBoost backtest comparison |
| `GET /ai/shortage-alerts?status=OPEN` | BB, SA, EO | Operational shortage alerts |
| `POST /ai/shortage-alerts/{id}/acknowledge` | BB | Workflow ack |
| `GET /ai/insights` | SA, BB, HA | Natural-language insight feed (scoped) |
| `GET /ai/models` | SA | Registry: versions, champion, metrics, drift |
| `POST /ai/models/{name}/retrain` | SA | Manual retrain trigger (async, returns job id) |
| `POST /chat/conversations` · `POST /chat/conversations/{id}/messages` | any + PUB (rate-limited) | Chatbot (AI-6) |

### 3.9 Notifications (`/notifications`), Users & Admin, Analytics

| Method & Path | Roles | Purpose |
|---|---|---|
| `GET /notifications?unreadOnly=` · `POST /notifications/{id}/read` · `POST /notifications/read-all` | any | Inbox |
| `GET /notifications/preferences` · `PUT /notifications/preferences` | any | Channel opt-ins |
| `GET /admin/users?role=&status=&q=` · `POST /admin/users/{id}/activate` / `deactivate` | SA | User management (deactivate revokes sessions) |
| `GET /admin/audit-logs?entityType=&entityId=&actor=&from=&to=` | SA (global), BB/HA (own tenant) | Audit viewer + `format=csv` export |
| `GET /admin/security-events?type=&from=&to=` | SA | Security log |
| `GET /analytics/executive` | SA | Global KPIs + recommendation feed |
| `GET /analytics/inventory?bankId=&from=&to=` | BB, SA | Inventory dashboard data |
| `GET /analytics/demand-supply?granularity=daily\|weekly\|monthly\|yearly` | BB, HA, SA | Overlaid series + gap insights |
| `GET /analytics/geographic?level=district` | SA | Density/availability by region |
| `GET /analytics/emergency` | EO, SA | Funnel + KPI series |
| `GET /analytics/campaigns?campaignId=` | BB, SA | Funnel metrics |
| `GET /analytics/donor-behavior` | BB, SA | Activity, frequency, retention, lapsing list |
| `GET /analytics/**?format=csv\|pdf` | as above | Every dashboard exports |

### 3.10 WebSocket topics (STOMP over `/ws`, JWT at handshake)

| Topic | Subscribers | Payload |
|---|---|---|
| `/topic/tenant.{tenantId}.requests` | HA, BB of tenant | Request status transitions |
| `/topic/tenant.{tenantId}.inventory` | BB of tenant | Unit count deltas |
| `/topic/emergency.board` | EO, SA | Board stage changes |
| `/user/queue/notifications` | each user | Personal notification push |
| `/user/queue/alerts` | donors | Emergency alert + response ack |

Server-side subscription interceptor verifies the JWT tenant claim against the topic — subscribing to another tenant's topic is rejected and logged as `ACCESS_DENIED`.

## 4. Representative DTOs (validation contract)

The patterns below set the standard every DTO in Phase 4 must follow.

```java
// POST /blood-requests
public record CreateBloodRequestDto(
    @NotNull BloodGroup bloodGroup,
    @NotNull Component component,
    @Min(1) @Max(50) int unitsRequested,
    @NotNull Priority priority,
    @Future Instant neededBy,
    @Size(max = 1000) String notes
) {}

// POST /auth/register
public record RegisterDto(
    @NotBlank @Email @Size(max = 254) String email,
    // ≥10 chars, upper, lower, digit (PRD US-1.1)
    @NotBlank @Pattern(regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).{10,72}$",
                       message = "password too weak") String password,
    @NotBlank @Size(max = 200) String fullName,
    @Pattern(regexp = "^\\+?[0-9]{10,15}$") String phone,
    @NotNull RegisterRole role,            // DONOR | PATIENT only
    @Valid DonorProfileDto donorProfile    // required iff role == DONOR
) {}

// POST /collections
public record RecordCollectionDto(
    @NotNull UUID donorId,
    UUID campId,
    @NotBlank @Size(max = 50) String unitNumber,
    @NotNull Component component,
    @Min(100) @Max(600) int volumeMl,
    @DecimalMin("5.0") @DecimalMax("25.0") BigDecimal hemoglobinGDl,
    @NotNull @PastOrPresent LocalDate donationDate
) {}

// Response: ranked donor for emergency matching — NOTE: no phone/email fields.
// Contact is platform-mediated; this DTO shape is the privacy guarantee.
public record MatchedDonorDto(
    UUID donorId,
    String displayName,          // first name + last initial
    BloodGroup bloodGroup,
    double distanceKm,
    int daysSinceLastDonation,
    double historicalResponseRate,
    Double predictedResponseProb, // null when AI-4 degraded
    double totalScore,
    List<ScoreFactorDto> factors  // {name, weight, rawValue, contribution}
) {}
```

**Validation standards**: every request DTO is a record with Bean Validation; enums deserialized strictly (unknown → 400); all string fields length-capped; collections size-capped (`@Size(max=50)` on `unitIds`); business rules beyond field shape (eligibility, state machine) live in services and return 422/409, never 500.

## 5. Backend ↔ AI Service Contract (internal, `http://ai-service:8000`)

| Method & Path | Purpose | Timeout | Fallback when down |
|---|---|---|---|
| `POST /v1/match` | AI-1 ranked donors | 3 s | rule-only ranking in backend (`degraded: true`) |
| `GET /v1/forecasts` | AI-2 series (reads `ai.demand_forecasts`) | 2 s | backend reads `ai.demand_forecasts` view directly (last materialized) |
| `POST /v1/shortage/evaluate` | AI-3 run (scheduler-invoked) | 30 s | skip cycle, alert SA via system notification |
| `POST /v1/response-probability` | AI-4 batch scores | 2 s | omit probability (null) |
| `POST /v1/campaigns/generate` | AI-5 draft + audience | 5 s | 503 `AI_UNAVAILABLE` (feature is AI-only) |
| `POST /v1/chat` | AI-6 RAG answer | 10 s | 503 `AI_UNAVAILABLE` + static FAQ links |
| `POST /v1/models/{name}/train` | retraining job | async | n/a |
| `GET /health` | circuit-breaker probe | 1 s | — |

Resilience4j on every call: 50% failure rate over 10 calls opens the circuit for 30 s; `X-Request-Id` forwarded; all AI responses carry `modelName`, `modelVersion`, `latencyMs` for the monitoring dashboard.

## 6. OpenAPI Skeleton

Springdoc config (Phase 4) groups the spec as: `auth`, `public`, `donor`, `blood-bank`, `hospital`, `requests`, `emergency`, `campaigns`, `ai`, `analytics`, `admin`. Each endpoint documents: summary, required role(s), request/response schemas, every error code from §2 it can emit, and rate-limit notes. Swagger UI at `/swagger-ui.html` (disabled in prod profile; spec JSON kept for tooling).

---

*Phase 2 complete. Next: Phase 3 — UI/UX design, wireframes, component hierarchy.*
