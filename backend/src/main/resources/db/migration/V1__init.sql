-- ============================================================================
-- BloodLink AI — PostgreSQL 16 DDL (Phase 2)
-- Becomes Flyway V1__init.sql in Phase 4.
-- Schemas: core (backend-owned), ai (AI-service-owned, pgvector).
-- Conventions: UUID PKs, timestamptz (UTC), VARCHAR+CHECK enums,
--              append-only log tables (no UPDATE/DELETE for app role).
-- ============================================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto;   -- gen_random_uuid()
CREATE EXTENSION IF NOT EXISTS citext;     -- case-insensitive email
CREATE EXTENSION IF NOT EXISTS vector;     -- pgvector (ai.kb_chunks)

CREATE SCHEMA IF NOT EXISTS core;
CREATE SCHEMA IF NOT EXISTS ai;

-- ============================================================================
-- CORE: IDENTITY & ACCESS
-- ============================================================================

CREATE TABLE core.blood_banks (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    name            varchar(200) NOT NULL,
    license_number  varchar(100) NOT NULL UNIQUE,
    status          varchar(30)  NOT NULL DEFAULT 'PENDING_VERIFICATION'
        CHECK (status IN ('PENDING_VERIFICATION','ACTIVE','SUSPENDED')),
    contact_email   citext       NOT NULL,
    contact_phone   varchar(20)  NOT NULL,
    address_line    varchar(300) NOT NULL,
    city            varchar(100) NOT NULL,
    district        varchar(100) NOT NULL,
    state           varchar(100) NOT NULL,
    pincode         varchar(10)  NOT NULL,
    latitude        double precision CHECK (latitude  BETWEEN -90  AND 90),
    longitude       double precision CHECK (longitude BETWEEN -180 AND 180),
    created_at      timestamptz  NOT NULL DEFAULT now(),
    updated_at      timestamptz  NOT NULL DEFAULT now()
);

CREATE TABLE core.hospitals (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    name            varchar(200) NOT NULL,
    license_number  varchar(100) NOT NULL UNIQUE,
    status          varchar(30)  NOT NULL DEFAULT 'PENDING_VERIFICATION'
        CHECK (status IN ('PENDING_VERIFICATION','ACTIVE','SUSPENDED')),
    bed_count       integer      CHECK (bed_count > 0),
    contact_email   citext       NOT NULL,
    contact_phone   varchar(20)  NOT NULL,
    address_line    varchar(300) NOT NULL,
    city            varchar(100) NOT NULL,
    district        varchar(100) NOT NULL,
    state           varchar(100) NOT NULL,
    pincode         varchar(10)  NOT NULL,
    latitude        double precision CHECK (latitude  BETWEEN -90  AND 90),
    longitude       double precision CHECK (longitude BETWEEN -180 AND 180),
    created_at      timestamptz  NOT NULL DEFAULT now(),
    updated_at      timestamptz  NOT NULL DEFAULT now()
);

CREATE TABLE core.users (
    id                    uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    email                 citext       NOT NULL UNIQUE,
    password_hash         varchar(100) NOT NULL,
    full_name             varchar(200) NOT NULL,
    phone                 varchar(20),
    role                  varchar(30)  NOT NULL
        CHECK (role IN ('SUPER_ADMIN','BLOOD_BANK_ADMIN','HOSPITAL_ADMIN',
                        'DONOR','PATIENT','EMERGENCY_OPERATOR')),
    status                varchar(20)  NOT NULL DEFAULT 'UNVERIFIED'
        CHECK (status IN ('UNVERIFIED','ACTIVE','LOCKED','DEACTIVATED')),
    email_verified_at     timestamptz,
    failed_login_attempts integer      NOT NULL DEFAULT 0,
    locked_until          timestamptz,
    blood_bank_id         uuid REFERENCES core.blood_banks(id),
    hospital_id           uuid REFERENCES core.hospitals(id),
    created_at            timestamptz  NOT NULL DEFAULT now(),
    updated_at            timestamptz  NOT NULL DEFAULT now(),
    -- staff users belong to at most one tenant, and only staff roles may have one
    CONSTRAINT chk_users_single_tenant CHECK (NOT (blood_bank_id IS NOT NULL AND hospital_id IS NOT NULL)),
    CONSTRAINT chk_users_tenant_role CHECK (
        (blood_bank_id IS NULL AND hospital_id IS NULL)
        OR (blood_bank_id IS NOT NULL AND role = 'BLOOD_BANK_ADMIN')
        OR (hospital_id  IS NOT NULL AND role = 'HOSPITAL_ADMIN')
    )
);

CREATE TABLE core.refresh_tokens (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     uuid         NOT NULL REFERENCES core.users(id) ON DELETE CASCADE,
    token_hash  varchar(64)  NOT NULL UNIQUE,          -- SHA-256 of the raw token
    family_id   uuid         NOT NULL,                  -- rotation family
    issued_at   timestamptz  NOT NULL DEFAULT now(),
    expires_at  timestamptz  NOT NULL,
    rotated_at  timestamptz,                            -- set when replaced
    revoked_at  timestamptz                             -- set on logout / reuse detection
);
CREATE INDEX idx_refresh_tokens_family ON core.refresh_tokens (family_id);
CREATE INDEX idx_refresh_tokens_user   ON core.refresh_tokens (user_id);

CREATE TABLE core.verification_tokens (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     uuid        NOT NULL REFERENCES core.users(id) ON DELETE CASCADE,
    token_hash  varchar(64) NOT NULL UNIQUE,
    type        varchar(20) NOT NULL CHECK (type IN ('EMAIL_VERIFY','PASSWORD_RESET')),
    expires_at  timestamptz NOT NULL,
    used_at     timestamptz,
    created_at  timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_verification_tokens_user ON core.verification_tokens (user_id, type);

-- ============================================================================
-- CORE: PARTY PROFILES
-- ============================================================================

CREATE TABLE core.donors (
    id                       uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id                  uuid NOT NULL UNIQUE REFERENCES core.users(id) ON DELETE CASCADE,
    blood_group              varchar(3) NOT NULL
        CHECK (blood_group IN ('A+','A-','B+','B-','AB+','AB-','O+','O-')),
    blood_group_verified     boolean     NOT NULL DEFAULT false,  -- set by blood bank
    date_of_birth            date        NOT NULL,
    gender                   varchar(10) NOT NULL CHECK (gender IN ('MALE','FEMALE','OTHER')),
    weight_kg                numeric(5,2) CHECK (weight_kg > 0),
    address_line             varchar(300),
    city                     varchar(100),
    district                 varchar(100),
    state                    varchar(100),
    pincode                  varchar(10),
    latitude                 double precision CHECK (latitude  BETWEEN -90  AND 90),
    longitude                double precision CHECK (longitude BETWEEN -180 AND 180),
    last_donation_date       date,                       -- denormalized cache (see design doc)
    alert_consent            boolean     NOT NULL DEFAULT true,
    alert_radius_km          integer     NOT NULL DEFAULT 25 CHECK (alert_radius_km BETWEEN 1 AND 200),
    medically_deferred_until date,
    permanent_deferral       boolean     NOT NULL DEFAULT false,
    deferral_reason          varchar(300),
    created_at               timestamptz NOT NULL DEFAULT now(),
    updated_at               timestamptz NOT NULL DEFAULT now()
);
-- matching pool pre-filter: consenting, not permanently deferred, by group
CREATE INDEX idx_donors_matching ON core.donors (blood_group)
    WHERE alert_consent AND NOT permanent_deferral;
CREATE INDEX idx_donors_geo  ON core.donors (latitude, longitude);
CREATE INDEX idx_donors_last_donation ON core.donors (last_donation_date);

CREATE TABLE core.patients (
    id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id      uuid NOT NULL UNIQUE REFERENCES core.users(id) ON DELETE CASCADE,
    blood_group  varchar(3) CHECK (blood_group IN ('A+','A-','B+','B-','AB+','AB-','O+','O-')),
    city         varchar(100),
    district     varchar(100),
    state        varchar(100),
    created_at   timestamptz NOT NULL DEFAULT now()
);

-- ============================================================================
-- CORE: CAMPS, COLLECTION & INVENTORY
-- ============================================================================

CREATE TABLE core.donation_camps (
    id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    blood_bank_id  uuid         NOT NULL REFERENCES core.blood_banks(id),
    name           varchar(200) NOT NULL,
    venue          varchar(300) NOT NULL,
    city           varchar(100) NOT NULL,
    district       varchar(100) NOT NULL,
    latitude       double precision CHECK (latitude  BETWEEN -90  AND 90),
    longitude      double precision CHECK (longitude BETWEEN -180 AND 180),
    starts_at      timestamptz  NOT NULL,
    ends_at        timestamptz  NOT NULL,
    capacity       integer      CHECK (capacity > 0),
    status         varchar(20)  NOT NULL DEFAULT 'DRAFT'
        CHECK (status IN ('DRAFT','PUBLISHED','COMPLETED','CANCELLED')),
    created_at     timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT chk_camp_window CHECK (ends_at > starts_at)
);
CREATE INDEX idx_camps_bank   ON core.donation_camps (blood_bank_id, starts_at DESC);
CREATE INDEX idx_camps_public ON core.donation_camps (starts_at) WHERE status = 'PUBLISHED';

CREATE TABLE core.camp_registrations (
    id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    camp_id    uuid        NOT NULL REFERENCES core.donation_camps(id) ON DELETE CASCADE,
    donor_id   uuid        NOT NULL REFERENCES core.donors(id) ON DELETE CASCADE,
    attended   boolean     NOT NULL DEFAULT false,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uq_camp_reg UNIQUE (camp_id, donor_id)
);

CREATE TABLE core.donations (
    id               uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    donor_id         uuid        NOT NULL REFERENCES core.donors(id),
    blood_bank_id    uuid        NOT NULL REFERENCES core.blood_banks(id),
    camp_id          uuid        REFERENCES core.donation_camps(id),
    donation_date    date        NOT NULL,
    component        varchar(20) NOT NULL
        CHECK (component IN ('WHOLE_BLOOD','RBC','PLASMA','PLATELETS')),
    volume_ml        integer     NOT NULL CHECK (volume_ml BETWEEN 100 AND 600),
    hemoglobin_g_dl  numeric(4,1) CHECK (hemoglobin_g_dl BETWEEN 5 AND 25),
    recorded_by      uuid        NOT NULL REFERENCES core.users(id),
    created_at       timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_donations_donor ON core.donations (donor_id, donation_date DESC);
CREATE INDEX idx_donations_bank  ON core.donations (blood_bank_id, donation_date DESC);
CREATE INDEX idx_donations_camp  ON core.donations (camp_id) WHERE camp_id IS NOT NULL;

CREATE TABLE core.blood_units (
    id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    unit_number    varchar(50)  NOT NULL,
    donation_id    uuid         NOT NULL UNIQUE REFERENCES core.donations(id),
    blood_bank_id  uuid         NOT NULL REFERENCES core.blood_banks(id),
    blood_group    varchar(3)   NOT NULL
        CHECK (blood_group IN ('A+','A-','B+','B-','AB+','AB-','O+','O-')),
    component      varchar(20)  NOT NULL
        CHECK (component IN ('WHOLE_BLOOD','RBC','PLASMA','PLATELETS')),
    status         varchar(20)  NOT NULL DEFAULT 'COLLECTED'
        CHECK (status IN ('COLLECTED','TESTING','AVAILABLE','RESERVED',
                          'DISTRIBUTED','EXPIRED','DISCARDED')),
    collected_on   date         NOT NULL,
    expiry_date    date,                                  -- set when cleared to AVAILABLE
    discard_reason varchar(300),
    version        bigint       NOT NULL DEFAULT 0,       -- JPA optimistic lock
    created_at     timestamptz  NOT NULL DEFAULT now(),
    updated_at     timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT uq_unit_number_per_bank UNIQUE (blood_bank_id, unit_number),
    CONSTRAINT chk_unit_expiry CHECK (expiry_date IS NULL OR expiry_date > collected_on),
    CONSTRAINT chk_unit_discard_reason CHECK (status <> 'DISCARDED' OR discard_reason IS NOT NULL)
);
-- hottest query in the system: availability by bank/group/component/status
CREATE INDEX idx_units_availability ON core.blood_units (blood_bank_id, blood_group, component, status);
-- expiry job + FEFO ordering
CREATE INDEX idx_units_expiry ON core.blood_units (expiry_date)
    WHERE status IN ('AVAILABLE','RESERVED');

CREATE TABLE core.unit_test_results (
    id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    unit_id    uuid        NOT NULL REFERENCES core.blood_units(id) ON DELETE CASCADE,
    test_type  varchar(30) NOT NULL
        CHECK (test_type IN ('HIV','HBV','HCV','SYPHILIS','MALARIA','BLOOD_GROUP_CONFIRM')),
    result     varchar(10) NOT NULL CHECK (result IN ('PASS','FAIL')),
    tested_at  timestamptz NOT NULL DEFAULT now(),
    tested_by  uuid        NOT NULL REFERENCES core.users(id),
    CONSTRAINT uq_test_per_unit UNIQUE (unit_id, test_type)
);

CREATE TABLE core.inventory_thresholds (
    id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    blood_bank_id  uuid        NOT NULL REFERENCES core.blood_banks(id) ON DELETE CASCADE,
    blood_group    varchar(3)  NOT NULL
        CHECK (blood_group IN ('A+','A-','B+','B-','AB+','AB-','O+','O-')),
    component      varchar(20) NOT NULL
        CHECK (component IN ('WHOLE_BLOOD','RBC','PLASMA','PLATELETS')),
    min_units      integer     NOT NULL CHECK (min_units >= 0),
    CONSTRAINT uq_threshold UNIQUE (blood_bank_id, blood_group, component)
);

-- ============================================================================
-- CORE: REQUESTS & EMERGENCY
-- ============================================================================

CREATE TABLE core.blood_requests (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tracking_code           varchar(12)  NOT NULL UNIQUE,        -- public tracking ref
    origin                  varchar(20)  NOT NULL
        CHECK (origin IN ('HOSPITAL','OPERATOR','PUBLIC')),
    hospital_id             uuid REFERENCES core.hospitals(id),
    assigned_blood_bank_id  uuid REFERENCES core.blood_banks(id),
    -- requester contact for non-hospital origins
    requester_name          varchar(200),
    requester_phone         varchar(20),
    requester_city          varchar(100),
    requester_hospital_name varchar(200),                        -- free text for public origin
    blood_group             varchar(3)   NOT NULL
        CHECK (blood_group IN ('A+','A-','B+','B-','AB+','AB-','O+','O-')),
    component               varchar(20)  NOT NULL DEFAULT 'WHOLE_BLOOD'
        CHECK (component IN ('WHOLE_BLOOD','RBC','PLASMA','PLATELETS')),
    units_requested         integer      NOT NULL CHECK (units_requested BETWEEN 1 AND 50),
    units_fulfilled         integer      NOT NULL DEFAULT 0,
    priority                varchar(10)  NOT NULL DEFAULT 'ROUTINE'
        CHECK (priority IN ('ROUTINE','URGENT','CRITICAL')),
    status                  varchar(25)  NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING','APPROVED','PARTIALLY_FULFILLED',
                          'FULFILLED','REJECTED','CANCELLED')),
    rejection_reason        varchar(300),
    needed_by               timestamptz,
    notes                   varchar(1000),
    created_by              uuid REFERENCES core.users(id),      -- null for public origin
    created_at              timestamptz  NOT NULL DEFAULT now(),
    updated_at              timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT chk_req_fulfilled CHECK (units_fulfilled BETWEEN 0 AND units_requested),
    CONSTRAINT chk_req_hospital_origin CHECK (origin <> 'HOSPITAL' OR hospital_id IS NOT NULL),
    CONSTRAINT chk_req_public_contact CHECK (
        origin = 'HOSPITAL'
        OR (requester_name IS NOT NULL AND requester_phone IS NOT NULL)
    )
);
CREATE INDEX idx_requests_board    ON core.blood_requests (status, priority, needed_by);
CREATE INDEX idx_requests_hospital ON core.blood_requests (hospital_id, created_at DESC)
    WHERE hospital_id IS NOT NULL;
CREATE INDEX idx_requests_bank     ON core.blood_requests (assigned_blood_bank_id, status)
    WHERE assigned_blood_bank_id IS NOT NULL;

CREATE TABLE core.request_status_history (
    id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    request_id     uuid        NOT NULL REFERENCES core.blood_requests(id) ON DELETE CASCADE,
    from_status    varchar(25),
    to_status      varchar(25) NOT NULL,
    actor_user_id  uuid        REFERENCES core.users(id),
    note           varchar(500),
    created_at     timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_req_history ON core.request_status_history (request_id, created_at);

CREATE TABLE core.unit_reservations (
    id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    unit_id      uuid        NOT NULL REFERENCES core.blood_units(id),
    request_id   uuid        NOT NULL REFERENCES core.blood_requests(id),
    status       varchar(15) NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE','RELEASED','FULFILLED')),
    reserved_by  uuid        NOT NULL REFERENCES core.users(id),
    reserved_at  timestamptz NOT NULL DEFAULT now(),
    released_at  timestamptz,
    fulfilled_at timestamptz
);
-- DB-level guard: a unit can have at most one ACTIVE reservation (defense in depth
-- below the application's optimistic lock)
CREATE UNIQUE INDEX uq_reservation_active_per_unit
    ON core.unit_reservations (unit_id) WHERE status = 'ACTIVE';
CREATE INDEX idx_reservations_request ON core.unit_reservations (request_id);

CREATE TABLE core.donor_alerts (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    request_id              uuid        NOT NULL REFERENCES core.blood_requests(id) ON DELETE CASCADE,
    donor_id                uuid        NOT NULL REFERENCES core.donors(id),
    wave                    integer     NOT NULL DEFAULT 1 CHECK (wave BETWEEN 1 AND 10),
    sent_at                 timestamptz NOT NULL DEFAULT now(),
    response                varchar(10) NOT NULL DEFAULT 'PENDING'
        CHECK (response IN ('PENDING','ACCEPTED','DECLINED','EXPIRED')),
    responded_at            timestamptz,
    decline_reason          varchar(300),
    predicted_response_prob numeric(4,3) CHECK (predicted_response_prob BETWEEN 0 AND 1),
    CONSTRAINT uq_alert_per_request_donor UNIQUE (request_id, donor_id)
);
CREATE INDEX idx_alerts_request ON core.donor_alerts (request_id, wave);
CREATE INDEX idx_alerts_donor   ON core.donor_alerts (donor_id, sent_at DESC);

CREATE TABLE core.shortage_alerts (
    id                   uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    blood_bank_id        uuid        NOT NULL REFERENCES core.blood_banks(id),
    blood_group          varchar(3)  NOT NULL
        CHECK (blood_group IN ('A+','A-','B+','B-','AB+','AB-','O+','O-')),
    component            varchar(20) NOT NULL
        CHECK (component IN ('WHOLE_BLOOD','RBC','PLASMA','PLATELETS')),
    risk_level           varchar(10) NOT NULL
        CHECK (risk_level IN ('LOW','MEDIUM','HIGH','CRITICAL')),
    days_until_shortage  integer     CHECK (days_until_shortage >= 0),
    recommendation       varchar(1000),
    status               varchar(15) NOT NULL DEFAULT 'OPEN'
        CHECK (status IN ('OPEN','ACKNOWLEDGED','RESOLVED')),
    model_version        varchar(50),
    acknowledged_by      uuid REFERENCES core.users(id),
    created_at           timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_shortage_open ON core.shortage_alerts (blood_bank_id, status, risk_level);

-- ============================================================================
-- CORE: CAMPAIGNS
-- ============================================================================

CREATE TABLE core.campaigns (
    id                 uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    blood_bank_id      uuid         NOT NULL REFERENCES core.blood_banks(id),
    shortage_alert_id  uuid         REFERENCES core.shortage_alerts(id),
    name               varchar(200) NOT NULL,
    channel            varchar(10)  NOT NULL CHECK (channel IN ('SMS','EMAIL','PUSH')),
    subject            varchar(200),                       -- email only
    content            text         NOT NULL,
    audience_criteria  jsonb        NOT NULL DEFAULT '{}'::jsonb,  -- segment definition
    status             varchar(15)  NOT NULL DEFAULT 'DRAFT'
        CHECK (status IN ('DRAFT','SCHEDULED','SENDING','SENT','CANCELLED')),
    scheduled_at       timestamptz,
    ai_generated       boolean      NOT NULL DEFAULT false,
    model_version      varchar(50),
    created_by         uuid         NOT NULL REFERENCES core.users(id),
    created_at         timestamptz  NOT NULL DEFAULT now(),
    updated_at         timestamptz  NOT NULL DEFAULT now()
);
CREATE INDEX idx_campaigns_bank ON core.campaigns (blood_bank_id, created_at DESC);
CREATE INDEX idx_campaigns_due  ON core.campaigns (scheduled_at) WHERE status = 'SCHEDULED';

CREATE TABLE core.campaign_recipients (
    id                   uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    campaign_id          uuid        NOT NULL REFERENCES core.campaigns(id) ON DELETE CASCADE,
    donor_id             uuid        NOT NULL REFERENCES core.donors(id),
    sent_at              timestamptz,
    delivered_at         timestamptz,
    opened_at            timestamptz,                      -- email tracking pixel
    clicked_at           timestamptz,
    registered_camp_id   uuid REFERENCES core.donation_camps(id),
    resulted_donation_id uuid REFERENCES core.donations(id),
    CONSTRAINT uq_campaign_recipient UNIQUE (campaign_id, donor_id)
);
CREATE INDEX idx_recipients_campaign ON core.campaign_recipients (campaign_id);

-- ============================================================================
-- CORE: NOTIFICATIONS (in-app inbox + transactional outbox)
-- ============================================================================

CREATE TABLE core.notifications (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     uuid         NOT NULL REFERENCES core.users(id) ON DELETE CASCADE,
    type        varchar(20)  NOT NULL
        CHECK (type IN ('EMERGENCY_ALERT','REQUEST_UPDATE','REMINDER','CAMP','CAMPAIGN','SYSTEM')),
    title       varchar(200) NOT NULL,
    body        varchar(1000) NOT NULL,
    link_path   varchar(300),                              -- SPA route to open
    read_at     timestamptz,
    created_at  timestamptz  NOT NULL DEFAULT now()
);
CREATE INDEX idx_notifications_unread ON core.notifications (user_id, created_at DESC)
    WHERE read_at IS NULL;
CREATE INDEX idx_notifications_user ON core.notifications (user_id, created_at DESC);

CREATE TABLE core.notification_outbox (
    id                 bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,   -- ordered poll
    aggregate_type     varchar(50)  NOT NULL,              -- e.g. BLOOD_REQUEST, CAMPAIGN
    aggregate_id       uuid         NOT NULL,
    channel            varchar(10)  NOT NULL CHECK (channel IN ('IN_APP','EMAIL','SMS','PUSH')),
    recipient_user_id  uuid         REFERENCES core.users(id),
    recipient_address  varchar(300),                       -- email/phone when no user (public requester)
    payload            jsonb        NOT NULL,
    status             varchar(10)  NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING','SENT','FAILED')),
    attempts           integer      NOT NULL DEFAULT 0,
    next_attempt_at    timestamptz  NOT NULL DEFAULT now(),
    last_error         varchar(500),
    created_at         timestamptz  NOT NULL DEFAULT now()
);
CREATE INDEX idx_outbox_poll ON core.notification_outbox (next_attempt_at)
    WHERE status = 'PENDING';

CREATE TABLE core.notification_deliveries (                 -- append-only delivery log
    id           bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    outbox_id    bigint       NOT NULL REFERENCES core.notification_outbox(id),
    channel      varchar(10)  NOT NULL,
    provider_ref varchar(200),                              -- gateway message id
    status       varchar(10)  NOT NULL CHECK (status IN ('SENT','FAILED')),
    detail       varchar(500),
    created_at   timestamptz  NOT NULL DEFAULT now()
);

CREATE TABLE core.notification_preferences (
    id        uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id   uuid        NOT NULL REFERENCES core.users(id) ON DELETE CASCADE,
    category  varchar(20) NOT NULL
        CHECK (category IN ('EMERGENCY_ALERT','REQUEST_UPDATE','REMINDER','CAMP','CAMPAIGN','SYSTEM')),
    in_app    boolean NOT NULL DEFAULT true,
    email     boolean NOT NULL DEFAULT true,
    sms       boolean NOT NULL DEFAULT false,
    push      boolean NOT NULL DEFAULT true,
    CONSTRAINT uq_pref UNIQUE (user_id, category)
);

-- ============================================================================
-- CORE: AUDIT, SECURITY & ACTIVITY (append-only)
-- ============================================================================

-- NOTE: partition-ready — when volume demands it, recreate as
-- PARTITION BY RANGE (created_at) with monthly partitions (Phase 9 ops guide).
CREATE TABLE core.audit_logs (
    id             bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    actor_user_id  uuid        REFERENCES core.users(id),
    actor_role     varchar(30),
    action         varchar(60) NOT NULL,                   -- e.g. UNIT_RESERVED, REQUEST_APPROVED
    entity_type    varchar(50) NOT NULL,
    entity_id      varchar(60) NOT NULL,
    before_state   jsonb,
    after_state    jsonb,
    ip_address     inet,
    request_id     varchar(60),                            -- X-Request-Id correlation
    created_at     timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_audit_entity ON core.audit_logs (entity_type, entity_id, created_at DESC);
CREATE INDEX idx_audit_actor  ON core.audit_logs (actor_user_id, created_at DESC);

CREATE TABLE core.security_events (
    id              bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id         uuid        REFERENCES core.users(id),
    email_attempted citext,
    event_type      varchar(30) NOT NULL
        CHECK (event_type IN ('LOGIN_SUCCESS','LOGIN_FAILURE','LOCKOUT','TOKEN_REUSE',
                              'ACCESS_DENIED','PASSWORD_RESET','LOGOUT')),
    ip_address      inet,
    user_agent      varchar(400),
    details         jsonb,
    created_at      timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_security_events_user ON core.security_events (user_id, created_at DESC);
CREATE INDEX idx_security_events_type ON core.security_events (event_type, created_at DESC);

CREATE TABLE core.activity_logs (
    id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id       uuid        NOT NULL REFERENCES core.users(id) ON DELETE CASCADE,
    activity_type varchar(50) NOT NULL,
    metadata      jsonb,
    created_at    timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_activity_user ON core.activity_logs (user_id, created_at DESC);

-- ============================================================================
-- CORE: CHATBOT CONVERSATIONS (PII-scrubbed before insert)
-- ============================================================================

CREATE TABLE core.chat_conversations (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     uuid REFERENCES core.users(id) ON DELETE SET NULL,  -- null = anonymous
    started_at  timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE core.chat_messages (
    id               uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    conversation_id  uuid        NOT NULL REFERENCES core.chat_conversations(id) ON DELETE CASCADE,
    sender           varchar(10) NOT NULL CHECK (sender IN ('USER','BOT')),
    content          text        NOT NULL,
    sources          jsonb,                                 -- cited KB sections (bot turns)
    created_at       timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_chat_messages ON core.chat_messages (conversation_id, created_at);

-- ============================================================================
-- AI SCHEMA (owned by FastAPI service; no FKs into core — loose coupling)
-- ============================================================================

CREATE TABLE ai.model_versions (
    id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    model_name    varchar(30) NOT NULL
        CHECK (model_name IN ('DONOR_MATCHING','DEMAND_PROPHET','DEMAND_XGB',
                              'SHORTAGE','RESPONSE_PREDICTION','CAMPAIGN_GEN','CHATBOT')),
    version       varchar(20) NOT NULL,
    trained_at    timestamptz NOT NULL DEFAULT now(),
    metrics       jsonb,                                    -- {"mape": 0.12, "auc": 0.79, ...}
    artifact_path varchar(300),
    is_champion   boolean     NOT NULL DEFAULT false,
    CONSTRAINT uq_model_version UNIQUE (model_name, version)
);
-- exactly one champion per model
CREATE UNIQUE INDEX uq_champion_per_model ON ai.model_versions (model_name) WHERE is_champion;

CREATE TABLE ai.predictions (
    id               bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    model_version_id uuid        NOT NULL REFERENCES ai.model_versions(id),
    prediction_type  varchar(30) NOT NULL,
    input_summary    jsonb       NOT NULL,
    output           jsonb       NOT NULL,
    latency_ms       integer,
    created_at       timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_predictions_model ON ai.predictions (model_version_id, created_at DESC);

CREATE TABLE ai.demand_forecasts (
    id                bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    model_version_id  uuid        NOT NULL REFERENCES ai.model_versions(id),
    blood_bank_ref    uuid,                                 -- core.blood_banks.id (no FK by design)
    region            varchar(100),                         -- district-level forecasts
    blood_group       varchar(3)  NOT NULL
        CHECK (blood_group IN ('A+','A-','B+','B-','AB+','AB-','O+','O-')),
    horizon           varchar(10) NOT NULL CHECK (horizon IN ('WEEKLY','MONTHLY','QUARTERLY')),
    period_start      date        NOT NULL,
    predicted_units   numeric(8,2) NOT NULL CHECK (predicted_units >= 0),
    lower_bound       numeric(8,2),
    upper_bound       numeric(8,2),
    created_at        timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_forecasts_lookup ON ai.demand_forecasts (blood_group, horizon, period_start);
CREATE INDEX idx_forecasts_bank   ON ai.demand_forecasts (blood_bank_ref, horizon, period_start);

CREATE TABLE ai.shortage_alerts_ai (
    id                  bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    model_version_id    uuid        NOT NULL REFERENCES ai.model_versions(id),
    blood_bank_ref      uuid        NOT NULL,
    blood_group         varchar(3)  NOT NULL,
    component           varchar(20) NOT NULL,
    risk_level          varchar(10) NOT NULL CHECK (risk_level IN ('LOW','MEDIUM','HIGH','CRITICAL')),
    days_until_shortage integer,
    inputs              jsonb,                              -- inventory snapshot + forecast used
    created_at          timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE ai.kb_documents (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    title           varchar(200) NOT NULL,
    category        varchar(20)  NOT NULL
        CHECK (category IN ('ELIGIBILITY','PROCESS','COMPATIBILITY','SCHEDULING','EMERGENCY','FAQ')),
    source_markdown text         NOT NULL,
    updated_at      timestamptz  NOT NULL DEFAULT now()
);

CREATE TABLE ai.kb_chunks (
    id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    document_id  uuid        NOT NULL REFERENCES ai.kb_documents(id) ON DELETE CASCADE,
    chunk_index  integer     NOT NULL,
    content      text        NOT NULL,
    embedding    vector(384) NOT NULL,                      -- all-MiniLM-L6-v2
    CONSTRAINT uq_chunk UNIQUE (document_id, chunk_index)
);
CREATE INDEX idx_kb_chunks_embedding ON ai.kb_chunks
    USING hnsw (embedding vector_cosine_ops);

-- ============================================================================
-- ROLES & GRANTS (least privilege; passwords injected via env in deployment)
-- ============================================================================

-- backend application role
-- CREATE ROLE bloodlink_app LOGIN PASSWORD :'app_password';
-- GRANT USAGE ON SCHEMA core TO bloodlink_app;
-- GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA core TO bloodlink_app;
-- append-only tables: revoke mutation
-- REVOKE UPDATE, DELETE ON core.audit_logs, core.security_events,
--        core.request_status_history, core.notification_deliveries,
--        core.activity_logs FROM bloodlink_app;
-- read-only view of forecasts for backend
-- GRANT USAGE ON SCHEMA ai TO bloodlink_app;
-- GRANT SELECT ON ai.demand_forecasts, ai.model_versions TO bloodlink_app;

-- AI service role
-- CREATE ROLE bloodlink_ai LOGIN PASSWORD :'ai_password';
-- GRANT USAGE ON SCHEMA ai TO bloodlink_ai;
-- GRANT ALL ON ALL TABLES IN SCHEMA ai TO bloodlink_ai;
-- GRANT USAGE ON ALL SEQUENCES IN SCHEMA ai TO bloodlink_ai;
-- read-only feature extraction from core
-- GRANT USAGE ON SCHEMA core TO bloodlink_ai;
-- GRANT SELECT ON core.donations, core.blood_requests, core.blood_units,
--        core.donors, core.donor_alerts, core.blood_banks TO bloodlink_ai;

-- ============================================================================
-- ANALYTICS HELPER VIEWS (read paths for dashboards; materialize in Phase 7
-- if measured load requires it)
-- ============================================================================

CREATE VIEW core.v_inventory_summary AS
SELECT blood_bank_id,
       blood_group,
       component,
       status,
       count(*)                                   AS unit_count,
       min(expiry_date) FILTER (WHERE status IN ('AVAILABLE','RESERVED')) AS nearest_expiry
FROM core.blood_units
GROUP BY blood_bank_id, blood_group, component, status;

CREATE VIEW core.v_request_sla AS
SELECT r.id,
       r.priority,
       r.status,
       r.created_at,
       min(h.created_at) FILTER (WHERE h.to_status = 'APPROVED')  AS approved_at,
       min(h.created_at) FILTER (WHERE h.to_status = 'FULFILLED') AS fulfilled_at
FROM core.blood_requests r
LEFT JOIN core.request_status_history h ON h.request_id = r.id
GROUP BY r.id;
