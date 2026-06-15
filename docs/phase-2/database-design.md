# BloodLink AI — Database Design (Phase 2)

PostgreSQL 16 · two schemas: `core` (owned by backend) and `ai` (owned by AI service, includes pgvector). Executable DDL: [ddl/schema.sql](ddl/schema.sql) — becomes Flyway `V1__init.sql` in Phase 4.

---

## 1. Design Principles

1. **3NF everywhere**, with deliberate, documented denormalization in exactly two places:
   - `donors.last_donation_date` (derivable from `donations`, cached for eligibility checks and matching filters — maintained transactionally on collection insert).
   - `blood_requests.units_fulfilled` (derivable from reservations — cached for list views; reconciled by trigger-free transactional update).
2. **UUID primary keys** (`gen_random_uuid()`): non-guessable in URLs, merge-safe across environments.
3. **Status fields as VARCHAR + CHECK constraints** rather than native enums — JPA-friendly, and adding a value is a one-line migration instead of an `ALTER TYPE`.
4. **Append-only logs** (`audit_logs`, `security_events`, `request_status_history`, notification logs): no UPDATE/DELETE grants for the app role.
5. **Soft state, hard history**: current state lives on the row (`blood_units.status`); every transition that matters for analytics also lands in a history table.
6. **All timestamps `timestamptz`**, UTC; dates that are calendar-semantic (donation date, expiry) are `date`.
7. **Money-grade concurrency** on inventory: `blood_units.version` for JPA optimistic locking + a partial unique index guaranteeing one active reservation per unit at the DB level (defense in depth below the application).

## 2. Entity-Relationship Diagram

```mermaid
erDiagram
    USERS ||--o| DONORS : "has profile"
    USERS ||--o| PATIENTS : "has profile"
    USERS ||--o{ REFRESH_TOKENS : owns
    USERS ||--o{ VERIFICATION_TOKENS : owns
    USERS ||--o{ NOTIFICATIONS : receives
    USERS }o--o| BLOOD_BANKS : "staff of"
    USERS }o--o| HOSPITALS : "staff of"

    BLOOD_BANKS ||--o{ DONATION_CAMPS : organizes
    BLOOD_BANKS ||--o{ DONATIONS : records
    BLOOD_BANKS ||--o{ BLOOD_UNITS : stocks
    BLOOD_BANKS ||--o{ CAMPAIGNS : runs
    BLOOD_BANKS ||--o{ INVENTORY_THRESHOLDS : configures

    DONORS ||--o{ DONATIONS : gives
    DONORS ||--o{ CAMP_REGISTRATIONS : registers
    DONORS ||--o{ DONOR_ALERTS : receives
    DONORS ||--o{ CAMPAIGN_RECIPIENTS : targeted

    DONATION_CAMPS ||--o{ CAMP_REGISTRATIONS : has
    DONATION_CAMPS ||--o{ DONATIONS : hosts

    DONATIONS ||--o| BLOOD_UNITS : yields
    BLOOD_UNITS ||--o{ UNIT_TEST_RESULTS : screened
    BLOOD_UNITS ||--o{ UNIT_RESERVATIONS : "reserved by"

    HOSPITALS ||--o{ BLOOD_REQUESTS : raises
    BLOOD_REQUESTS ||--o{ REQUEST_STATUS_HISTORY : tracks
    BLOOD_REQUESTS ||--o{ UNIT_RESERVATIONS : reserves
    BLOOD_REQUESTS ||--o{ DONOR_ALERTS : "fans out"
    BLOOD_REQUESTS }o--o| BLOOD_BANKS : "assigned to"

    CAMPAIGNS ||--o{ CAMPAIGN_RECIPIENTS : targets
    CAMPAIGNS }o--o| SHORTAGE_ALERTS : "triggered by"

    NOTIFICATIONS ||--o{ NOTIFICATION_DELIVERIES : "delivered via"

    USERS ||--o{ AUDIT_LOGS : acts
    USERS ||--o{ SECURITY_EVENTS : triggers
    USERS ||--o{ CHAT_CONVERSATIONS : starts
    CHAT_CONVERSATIONS ||--o{ CHAT_MESSAGES : contains
```

`ai` schema (separate ownership, FK-free toward `core` by design — loose coupling):

```mermaid
erDiagram
    MODEL_VERSIONS ||--o{ PREDICTIONS : produces
    MODEL_VERSIONS ||--o{ DEMAND_FORECASTS : produces
    MODEL_VERSIONS ||--o{ SHORTAGE_ALERTS_AI : produces
    KB_DOCUMENTS ||--o{ KB_CHUNKS : "split into"
```

> `ai.shortage_alerts_ai` is the raw model output; `core.shortage_alerts` is the operational alert the backend creates from it (with acknowledgement workflow). Keeping them separate lets the AI service be rebuilt/retrained without touching operational state.

## 3. Table Catalog (core schema)

### 3.1 Identity & access

| Table | Purpose | Key columns / notes |
|---|---|---|
| `users` | All accounts, every role | `email` (citext, unique), `password_hash`, `role` CHECK ∈ {SUPER_ADMIN, BLOOD_BANK_ADMIN, HOSPITAL_ADMIN, DONOR, PATIENT, EMERGENCY_OPERATOR}, `status` CHECK ∈ {UNVERIFIED, ACTIVE, LOCKED, DEACTIVATED}, `failed_login_attempts`, `locked_until`, `blood_bank_id`/`hospital_id` nullable tenant FKs (CHECK: at most one set, and only for tenant-staff roles) |
| `refresh_tokens` | Rotation + reuse detection | `token_hash` (never the raw token), `family_id` (revoke whole family), `rotated_at`, `revoked_at`, `expires_at` |
| `verification_tokens` | Email verify + password reset | `token_hash`, `type` CHECK ∈ {EMAIL_VERIFY, PASSWORD_RESET}, `used_at`, `expires_at` |

### 3.2 Parties

| Table | Purpose | Key columns / notes |
|---|---|---|
| `blood_banks` | Tenant | `name`, `license_number` (unique), `status` ∈ {PENDING_VERIFICATION, ACTIVE, SUSPENDED}, address fields, `latitude`/`longitude`, contact |
| `hospitals` | Tenant | same shape as blood_banks + `bed_count` |
| `donors` | Donor profile (1:1 users) | `user_id` unique FK, `blood_group` CHECK ∈ 8 groups, `date_of_birth`, `gender`, `weight_kg`, address + `latitude`/`longitude`, `last_donation_date` (denormalized), `alert_consent`, `alert_radius_km`, `medically_deferred_until`, `permanent_deferral` + reason |
| `patients` | Patient profile (1:1 users) | minimal: `blood_group` (optional), contact, address |

### 3.3 Collection & inventory

| Table | Purpose | Key columns / notes |
|---|---|---|
| `donation_camps` | Drives/camps | `blood_bank_id`, venue, geo, `starts_at`/`ends_at`, `capacity`, `status` ∈ {DRAFT, PUBLISHED, COMPLETED, CANCELLED} |
| `camp_registrations` | Donor interest | unique (`camp_id`,`donor_id`), `attended` flag |
| `donations` | Collection events | `donor_id`, `blood_bank_id`, `camp_id` nullable, `donation_date`, `component`, `volume_ml`, `hemoglobin_g_dl` |
| `blood_units` | **The atomic inventory item** | `unit_number` unique per bank, `donation_id` unique FK (one unit per donation in v1), `blood_bank_id`, `blood_group`, `component` ∈ {WHOLE_BLOOD, RBC, PLASMA, PLATELETS}, `status` ∈ {COLLECTED, TESTING, AVAILABLE, RESERVED, DISTRIBUTED, EXPIRED, DISCARDED}, `collected_on`, `expiry_date` (set on clearance: whole blood/RBC +35 d, plasma +365 d, platelets +5 d), `discard_reason`, `version` bigint (optimistic lock) |
| `unit_test_results` | Screening pipeline | `unit_id`, `test_type` ∈ {HIV, HBV, HCV, SYPHILIS, MALARIA, BLOOD_GROUP_CONFIRM}, `result` ∈ {PASS, FAIL}, `tested_at`, `tested_by` |
| `inventory_thresholds` | Min-stock config | unique (`blood_bank_id`,`blood_group`,`component`), `min_units` |

### 3.4 Requests & emergency

| Table | Purpose | Key columns / notes |
|---|---|---|
| `blood_requests` | All requests | `hospital_id` nullable (public/operator origin), `assigned_blood_bank_id` nullable, `origin` ∈ {HOSPITAL, OPERATOR, PUBLIC}, requester contact fields for non-hospital origins, `blood_group`, `component`, `units_requested` CHECK > 0, `units_fulfilled` (denorm, CHECK ≤ requested), `priority` ∈ {ROUTINE, URGENT, CRITICAL}, `status` (state machine §3.2 of architecture), `needed_by`, `tracking_code` unique (public tracking), `created_by` |
| `request_status_history` | SLA backbone | `request_id`, `from_status`, `to_status`, `actor_user_id`, `note`, `created_at` — append-only |
| `unit_reservations` | Reservation events | `unit_id`, `request_id`, `status` ∈ {ACTIVE, RELEASED, FULFILLED}, `reserved_by`, timestamps. **Partial unique index**: one ACTIVE reservation per unit |
| `donor_alerts` | Emergency fan-out | `request_id`, `donor_id`, `wave` int, `sent_at`, `response` ∈ {PENDING, ACCEPTED, DECLINED, EXPIRED}, `responded_at`, `decline_reason`, `predicted_response_prob` (snapshot from AI-4 at send time — training label source) |
| `shortage_alerts` | Operational shortage alerts | `blood_bank_id`, `blood_group`, `component`, `risk_level` ∈ {LOW, MEDIUM, HIGH, CRITICAL}, `days_until_shortage`, `recommendation` text, `status` ∈ {OPEN, ACKNOWLEDGED, RESOLVED}, `model_version` |

### 3.5 Campaigns & engagement

| Table | Purpose | Key columns / notes |
|---|---|---|
| `campaigns` | Campaign master | `blood_bank_id`, `shortage_alert_id` nullable, `name`, `channel` ∈ {SMS, EMAIL, PUSH}, `content`, `audience_criteria` jsonb (the segment definition), `status` ∈ {DRAFT, SCHEDULED, SENDING, SENT, CANCELLED}, `scheduled_at`, `ai_generated`, `model_version` |
| `campaign_recipients` | Per-recipient tracking | unique (`campaign_id`,`donor_id`), `sent_at`, `delivered_at`, `opened_at`, `clicked_at`, `registered_camp_id` nullable, `resulted_donation_id` nullable — powers funnel analytics |

### 3.6 Notifications

| Table | Purpose | Key columns / notes |
|---|---|---|
| `notifications` | In-app inbox | `user_id`, `type` ∈ {EMERGENCY_ALERT, REQUEST_UPDATE, REMINDER, CAMP, CAMPAIGN, SYSTEM}, `title`, `body`, `link_path`, `read_at`, `created_at` |
| `notification_outbox` | Transactional outbox | `aggregate_type`, `aggregate_id`, `channel` ∈ {IN_APP, EMAIL, SMS, PUSH}, `recipient_user_id`, `payload` jsonb, `status` ∈ {PENDING, SENT, FAILED}, `attempts`, `next_attempt_at`, `last_error` — dispatcher polls PENDING ordered by `next_attempt_at` |
| `notification_deliveries` | Delivery log per channel attempt | `outbox_id`, `channel`, `provider_ref`, `status`, `created_at` — append-only |
| `notification_preferences` | Per-user channel opt-in | unique (`user_id`,`category`), booleans per channel |

### 3.7 Audit & activity

| Table | Purpose | Key columns / notes |
|---|---|---|
| `audit_logs` | Every state change | `actor_user_id`, `actor_role`, `action` (e.g., `UNIT_RESERVED`), `entity_type`, `entity_id`, `before_state` jsonb, `after_state` jsonb, `ip_address`, `request_id` (correlation), `created_at` — append-only, monthly range partitions ready (partition keys in DDL comments) |
| `security_events` | Authn/authz signals | `user_id` nullable, `email_attempted`, `event_type` ∈ {LOGIN_SUCCESS, LOGIN_FAILURE, LOCKOUT, TOKEN_REUSE, ACCESS_DENIED, PASSWORD_RESET, LOGOUT}, `ip_address`, `user_agent`, `details` jsonb — append-only |
| `activity_logs` | Coarse user activity (page/feature usage for behavior analytics) | `user_id`, `activity_type`, `metadata` jsonb, `created_at` |

### 3.8 Chatbot (core side)

| Table | Purpose | Key columns / notes |
|---|---|---|
| `chat_conversations` | Session container | `user_id` nullable (anonymous public users), `started_at` |
| `chat_messages` | Turns | `conversation_id`, `sender` ∈ {USER, BOT}, `content` (PII-scrubbed before insert), `sources` jsonb, `created_at` |

## 4. Table Catalog (ai schema)

| Table | Purpose | Key columns / notes |
|---|---|---|
| `model_versions` | Model registry | `model_name` ∈ {DONOR_MATCHING, DEMAND_PROPHET, DEMAND_XGB, SHORTAGE, RESPONSE_PREDICTION, CAMPAIGN_GEN, CHATBOT}, `version`, `trained_at`, `metrics` jsonb (MAPE/AUC/etc.), `artifact_path`, `is_champion` (partial unique index: one champion per model_name) |
| `predictions` | Every served prediction | `model_version_id`, `prediction_type`, `input_summary` jsonb, `output` jsonb, `latency_ms`, `created_at` — drift monitoring source |
| `demand_forecasts` | Materialized forecast rows | `region`/`blood_bank_ref`, `blood_group`, `horizon` ∈ {WEEKLY, MONTHLY, QUARTERLY}, `period_start`, `predicted_units`, `lower_bound`, `upper_bound`, `model_version_id` — backend reads these for charts (read-only view exposed) |
| `shortage_alerts_ai` | Raw shortage model output | mirrors core alert fields + `inputs` jsonb |
| `kb_documents` | Chatbot knowledge base | `title`, `category` ∈ {ELIGIBILITY, PROCESS, COMPATIBILITY, SCHEDULING, EMERGENCY, FAQ}, `source_markdown`, `updated_at` |
| `kb_chunks` | RAG chunks | `document_id`, `chunk_index`, `content`, `embedding vector(384)` (all-MiniLM-L6-v2), HNSW index |

## 5. Index Strategy

Beyond PK/unique indexes, each index below is justified by a named query path:

| Index | Serves |
|---|---|
| `users (lower(email))` via citext unique | login lookup |
| `refresh_tokens (token_hash)`, `(family_id)` | refresh validation; family revocation |
| `donors (blood_group) WHERE alert_consent AND NOT permanent_deferral` (partial) | matching pool pre-filter |
| `donors (latitude, longitude)` | bounding-box pre-filter before haversine (PostGIS upgrade path documented; v1 stays plain columns) |
| `donors (last_donation_date)` | eligibility/reminder scans |
| `blood_units (blood_bank_id, blood_group, component, status)` composite | the single hottest query: availability lookups |
| `blood_units (expiry_date) WHERE status IN ('AVAILABLE','RESERVED')` (partial) | nightly expiry job + FEFO ordering |
| `unit_reservations (unit_id) WHERE status='ACTIVE'` **partial UNIQUE** | DB-level double-reservation guard |
| `blood_requests (status, priority, needed_by)` | dashboards & emergency board |
| `blood_requests (hospital_id, created_at DESC)` | hospital request list |
| `blood_requests (tracking_code)` unique | public tracking |
| `request_status_history (request_id, created_at)` | timeline render |
| `donor_alerts (request_id, wave)` / `(donor_id, sent_at DESC)` | wave tally; donor alert history; AI-4 training extraction |
| `notifications (user_id, created_at DESC) WHERE read_at IS NULL` (partial) | unread badge |
| `notification_outbox (status, next_attempt_at)` | dispatcher poll |
| `audit_logs (entity_type, entity_id, created_at DESC)` / `(actor_user_id, created_at DESC)` | audit viewer filters |
| `campaign_recipients (campaign_id)` + funnel timestamp columns | campaign analytics |
| `ai.kb_chunks` HNSW (`embedding vector_cosine_ops`) | RAG top-k |
| `ai.demand_forecasts (blood_group, horizon, period_start)` | forecast charts |

**Deliberately not indexed**: low-cardinality flags alone (`status` without tenant), free-text columns (no search requirement in v1), history tables beyond their access patterns — every index is write-amplification on the collection path.

## 6. Integrity Rules Enforced in the Database

1. CHECK constraints on every status/enum column (full lists in DDL).
2. `blood_units`: `expiry_date > collected_on`; `discard_reason` required when status `DISCARDED` (CHECK with status).
3. `blood_requests`: `units_fulfilled BETWEEN 0 AND units_requested`; hospital origin ⇒ `hospital_id NOT NULL`; public origin ⇒ contact fields NOT NULL.
4. `users`: tenant FK consistency with role (CHECK).
5. One ACTIVE reservation per unit (partial unique index — the application's optimistic lock is the first line, this is the last).
6. App role `bloodlink_app` gets **no UPDATE/DELETE** on `audit_logs`, `security_events`, `request_status_history`, `notification_deliveries` (GRANT section in DDL).
7. All FKs indexed on the referencing side where the reverse lookup exists (listed above).

## 7. Data Lifecycle & Volumetrics (design targets)

| Table | 1-yr volume (regional deployment) | Policy |
|---|---|---|
| `blood_units` | ~100k rows | Keep forever (medical traceability) |
| `donor_alerts` | ~500k | Keep — AI-4 training data |
| `notifications` | ~2M | Purge read > 180 days (job, Phase 4) |
| `notification_outbox` | ~2M | Purge SENT > 30 days |
| `audit_logs` | ~5M | Partition-ready by month; archive > 2 yrs |
| `ai.predictions` | ~1M | Downsample > 90 days |

---

*Executable DDL: [ddl/schema.sql](ddl/schema.sql). API surface over this model: [api-design.md](api-design.md).*
