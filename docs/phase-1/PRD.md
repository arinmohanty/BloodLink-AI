# BloodLink AI — Product Requirements Document (PRD)

| Field | Value |
|---|---|
| Product | BloodLink AI — Intelligent Blood Management, Emergency Response & Analytics Platform |
| Version | 1.0 |
| Date | 13 June 2026 |
| Status | Approved for Phase 2 (Architecture) |
| Document Owner | Product Management |

---

## 1. Executive Summary

BloodLink AI is a multi-tenant healthcare SaaS platform that digitizes and intelligently optimizes the entire blood supply chain — from donor recruitment and blood collection, through testing and inventory management, to hospital fulfillment and emergency response.

Today, blood logistics in most regions runs on phone calls, spreadsheets, and WhatsApp groups. Hospitals discover shortages at the moment of need. Blood banks discard expired units while neighboring districts face deficits. Willing donors are never contacted because nobody knows who they are, where they are, or whether they are eligible.

BloodLink AI replaces this with a connected ecosystem where:

- **Inventory is visible in real time** across every participating blood bank.
- **Demand is forecast** weeks ahead using time-series ML (Prophet, XGBoost).
- **Shortages are predicted before they happen**, with per-blood-group risk levels and days-to-shortage estimates.
- **Emergencies trigger AI-ranked donor matching** in seconds, scoring donors on compatibility, distance, eligibility, and historical response behavior.
- **Campaigns are auto-generated** to recruit exactly the donors a region will need.
- **Decision-makers get a single pane of glass**: executive, inventory, geographic, emergency, and AI-insight dashboards.

## 2. Problem Statement

| # | Problem | Impact |
|---|---|---|
| P1 | No real-time visibility of blood stock across blood banks | Hospitals call multiple banks during emergencies; precious minutes lost |
| P2 | Reactive, not predictive, inventory management | ~10–15% of collected units expire unused while shortages persist elsewhere |
| P3 | Donor databases are stale and unsegmented | Mass SMS blasts get <2% response; rare-group donors untracked |
| P4 | Emergency requests rely on personal networks | Unfair, unreliable, untraceable; no SLA, no audit trail |
| P5 | No demand forecasting | Camps scheduled by convenience, not by projected need |
| P6 | Fragmented data, zero analytics | Administrators cannot answer basic questions (fulfillment rate, donor retention, regional gaps) |

## 3. Goals & Success Metrics

### 3.1 Product Goals

1. **G1 — Connect**: One platform for donors, blood banks, hospitals, patients, and emergency operators.
2. **G2 — See**: Real-time, unit-level inventory across all participating blood banks.
3. **G3 — Predict**: Forecast demand and shortages per blood group, per region.
4. **G4 — Respond**: Cut emergency request-to-match time from hours to minutes via AI donor ranking.
5. **G5 — Recruit**: AI-generated, targeted donor campaigns instead of blanket messaging.
6. **G6 — Decide**: Enterprise analytics with natural-language AI insights for every stakeholder.

### 3.2 Success Metrics (KPIs)

| KPI | Baseline (manual) | Target (Year 1) |
|---|---|---|
| Average emergency match time | 2–6 hours | < 15 minutes |
| Emergency fulfillment rate | ~60% | ≥ 90% |
| Blood unit expiry (wastage) rate | 10–15% | < 5% |
| Demand forecast accuracy (MAPE) | n/a | ≤ 15% weekly |
| Donor campaign response rate | < 2% | ≥ 10% (AI-targeted) |
| Donor retention (repeat within 12 months) | ~20% | ≥ 35% |
| Platform uptime | n/a | 99.5% |
| API p95 latency | n/a | < 500 ms |

## 4. Target Users & Personas

### Persona 1 — Rohan, 26, First-Time Donor
Software engineer in Bhubaneswar. Wants donating to be as easy as booking a cab: check eligibility, find a camp, get reminded when he's eligible again, and feel the impact ("your blood helped 3 patients").

**Needs**: eligibility checker, nearby camps, donation history, reminders, emergency alerts he can accept/decline in one tap.

### Persona 2 — Dr. Meera, Blood Bank Medical Officer
Runs a regional blood bank handling 200+ units/week. Spends hours on registers and expiry checks. Fears discarding rare-group units.

**Needs**: collection→testing→inventory pipeline, FEFO (first-expiry-first-out) alerts, shortage forecasts, one-click campaign generation, distribution tracking.

### Persona 3 — Suresh, Hospital Blood Coordinator
Coordinates transfusions for a 400-bed hospital. During trauma cases he calls 5 banks hoping someone has O−.

**Needs**: live cross-bank availability, structured request workflow with SLA tracking, emergency escalation, request analytics.

### Persona 4 — Anita, Emergency Operator (24×7 Helpline)
Receives panicked calls from patient families. Needs to convert a phone call into a fulfilled blood request as fast as possible.

**Needs**: rapid request intake, AI-ranked donor list with contact workflow, real-time status board, escalation paths.

### Persona 5 — Vikram, Platform Super Admin
Operates the SaaS platform. Onboards blood banks and hospitals, monitors AI model health, ensures compliance and security.

**Needs**: tenant management, global analytics, AI monitoring, audit/security logs, report exports.

### Persona 6 — Lakshmi, Patient / Family Member
Her father needs 2 units of B+ for surgery on Friday. She doesn't know how blood requests work.

**Needs**: simple public emergency request form, request status tracking, guidance chatbot.

## 5. User Roles & Permissions Matrix

Six roles with strict RBAC. ✅ full · 🔶 own/scoped records only · ❌ none.

| Capability | Super Admin | Blood Bank Admin | Hospital Admin | Donor | Patient | Emergency Operator |
|---|---|---|---|---|---|---|
| Manage platform users (all tenants) | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ |
| Onboard/manage blood banks | ✅ | 🔶 (own profile) | ❌ | ❌ | ❌ | ❌ |
| Onboard/manage hospitals | ✅ | ❌ | 🔶 (own profile) | ❌ | ❌ | ❌ |
| Manage donors | ✅ (view) | 🔶 (registered with bank) | ❌ | 🔶 (self) | ❌ | 🔶 (view for matching) |
| Record blood collection | ❌ | ✅ | ❌ | ❌ | ❌ | ❌ |
| Record blood testing results | ❌ | ✅ | ❌ | ❌ | ❌ | ❌ |
| Manage inventory (units, expiry, reservation) | ✅ (view all) | 🔶 (own bank) | 🔶 (view availability) | ❌ | ❌ | 🔶 (view availability) |
| Create blood request | ❌ | ❌ | ✅ | ❌ | ✅ (emergency form) | ✅ (on behalf of caller) |
| Approve/fulfill blood request | ❌ | 🔶 (requests to own bank) | ❌ | ❌ | ❌ | ❌ |
| Trigger emergency donor matching | ❌ | ✅ | ✅ | ❌ | ❌ | ✅ |
| Respond to donor alerts (accept/decline) | ❌ | ❌ | ❌ | ✅ | ❌ | ❌ |
| Create/launch campaigns | ✅ (monitor) | ✅ | ❌ | ❌ | ❌ | ❌ |
| View executive analytics (global) | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ |
| View analytics (own scope) | ✅ | ✅ | ✅ | 🔶 (personal stats) | 🔶 (own requests) | ✅ (emergency KPIs) |
| View AI forecasts & insights | ✅ | ✅ | ✅ | ❌ | ❌ | 🔶 (shortage alerts) |
| Monitor AI models (drift, accuracy) | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ |
| View audit & security logs | ✅ | 🔶 (own bank actions) | 🔶 (own hospital actions) | ❌ | ❌ | ❌ |
| Use AI chatbot | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ |
| Export reports | ✅ | 🔶 | 🔶 | ❌ | ❌ | 🔶 |

> Phase 2 will translate this matrix into Spring Security authorities and method-level `@PreAuthorize` rules; the matrix is the single source of truth.

## 6. Scope

### 6.1 In Scope (v1.0)

1. **Public website** — landing, about, services, donation guide, compatibility guide, eligibility checker, blog, FAQ, contact, public emergency request, auth pages.
2. **Authentication & RBAC** — registration, login, JWT + refresh tokens, email verification, password reset, 6 roles.
3. **Donor module** — profile, eligibility engine (56/84-day rules + medical screening), donation history, reminders, nearby camps, alert response.
4. **Blood bank module** — donor management, collection, testing workflow, unit-level inventory with expiry/FEFO, reservation, distribution, camp & campaign management.
5. **Hospital module** — requests (standard + emergency), cross-bank availability view, fulfillment tracking, analytics.
6. **Emergency response** — operator console, request intake, AI donor matching, live status board.
7. **AI modules (6)** — donor matching, demand prediction, shortage forecasting, donor response prediction, campaign generator, RAG chatbot.
8. **Analytics center (8 dashboards)** — executive, inventory, demand vs supply, geographic, emergency response, AI insights, campaign, donor behavior.
9. **Platform admin** — user/tenant management, AI monitoring, audit & security logs, reports & export.
10. **Realtime** — WebSocket push for inventory changes, request status, emergency alerts, notifications.
11. **Notifications** — in-app notification center; email; SMS/push via pluggable gateway abstraction (simulated providers in dev).

### 6.2 Out of Scope (v1.0) — with rationale

| Item | Rationale |
|---|---|
| Native mobile apps | Responsive web first; API-first design keeps apps possible later without backend redesign |
| Payment processing | Blood is donated, not sold; processing fees handled offline by institutions |
| Cold-chain IoT integration | Architecture leaves hooks (unit events table); hardware out of v1 |
| Government compliance reporting (e.g., eRaktKosh sync) | Designed-for, not built; export formats prepared in reports module |
| Multi-language UI | English first; i18n-ready component patterns from day 1 |
| Live GPS donor tracking | Privacy-sensitive; v1 uses stored coordinates + haversine distance |

## 7. Functional Requirements (Summary)

Numbered FR groups; full decomposition in [feature-breakdown.md](feature-breakdown.md), testable detail in [user-stories.md](user-stories.md).

- **FR-1 Authentication & Authorization** — registration per role, JWT access (15 min) + rotating refresh (7 days), email verification, password reset, account lockout, RBAC per §5.
- **FR-2 Donor Management** — demographic + medical profile, geo-location, eligibility computation, donation history, reminder scheduling.
- **FR-3 Blood Bank Operations** — collection records (linked to donor + camp), testing pipeline (pending → tested → cleared/discarded), unit-level inventory with status lifecycle (`AVAILABLE → RESERVED → DISTRIBUTED | EXPIRED | DISCARDED`), FEFO expiry alerts.
- **FR-4 Hospital Requests** — request lifecycle (`PENDING → APPROVED → FULFILLED | PARTIALLY_FULFILLED | REJECTED | CANCELLED`), priority levels (ROUTINE / URGENT / CRITICAL), SLA timestamps at every transition.
- **FR-5 Emergency Response** — public + operator intake, automatic compatibility expansion (e.g., O− fallback), AI donor ranking, notification fan-out, accept/decline tracking, escalation.
- **FR-6 AI Services** — six modules per §8, exposed as versioned FastAPI endpoints consumed by the Spring backend.
- **FR-7 Campaigns** — AI-drafted SMS/email/push content, audience segmentation, scheduling, delivery + response tracking.
- **FR-8 Analytics** — eight dashboards, time-range filters, drill-downs, CSV/PDF export, natural-language insight feed.
- **FR-9 Notifications** — in-app center, read/unread, preferences, channel abstraction (email/SMS/push).
- **FR-10 Audit** — immutable audit log of every state-changing action (who, what, when, before/after), security event log (logins, failures, permission denials).

## 8. AI Module Requirements

| # | Module | Input | Output | Technique | Acceptance Threshold |
|---|---|---|---|---|---|
| AI-1 | Emergency Donor Matching | Request (blood group, location, urgency) + donor pool | Ranked donor list with per-factor score breakdown | Weighted scoring: compatibility filter → distance (haversine), recency of donation, historical response rate, declared availability | Top-20 list in < 3 s for 100k-donor pool; every score explainable |
| AI-2 | Blood Demand Prediction | Historical requests, seasonality, region | Weekly/monthly/quarterly forecasts per blood group | Prophet vs XGBoost, champion/challenger; backtested | MAPE ≤ 15% weekly on holdout |
| AI-3 | Shortage Forecasting | Current inventory + AI-2 forecast + expiry schedule | Days-until-shortage, risk level (LOW/MEDIUM/HIGH/CRITICAL) per group per bank | Inventory depletion simulation against forecast demand | Alerts ≥ 5 days before projected stockout |
| AI-4 | Donor Response Prediction | Donor features (response history, frequency, recency, distance) | Probability of responding to an alert, with confidence | Gradient-boosted classifier (XGBoost) | AUC ≥ 0.75 on holdout |
| AI-5 | Smart Campaign Generator | Shortage signal + target segment + channel | Ready-to-send SMS/email/push copy + audience list | Template + slot-filling over AI-3/AI-4 outputs | Generated campaign reviewable & editable before send |
| AI-6 | Healthcare Chatbot | User question | Grounded answer with source | RAG: curated knowledge base → embeddings → vector store → retrieval → response | Answers only from KB; refuses medical diagnosis; cites source section |

**Cross-cutting AI requirements**: every prediction persisted with model version; AI monitoring dashboard tracks accuracy drift; all AI outputs are advisory — humans confirm clinical/operational actions.

## 9. Non-Functional Requirements

| Category | Requirement |
|---|---|
| Performance | API p95 < 500 ms; dashboard initial load < 3 s; AI matching < 3 s; forecast batch jobs off the request path |
| Scalability | Stateless backend (horizontal scaling); DB connection pooling; AI service independently scalable; pagination everywhere; WebSocket topic sharding by tenant |
| Availability | 99.5% uptime target; graceful AI-service degradation (platform functions without AI; AI features show "temporarily unavailable") |
| Security | OWASP Top 10; JWT + rotation; BCrypt (strength 12); rate limiting on auth & public endpoints; parameterized queries only; CSP headers; CSRF protection for cookie flows; full audit trail |
| Privacy | Donor contact details never exposed to requesters — platform mediates contact; consent flags for alerts; data minimization on public endpoints |
| Usability | WCAG 2.1 AA; dark + light mode; responsive 360 px → 4K; keyboard navigable |
| Reliability | Idempotent request creation; optimistic locking on inventory mutations; outbox pattern for notifications |
| Maintainability | Modular monolith backend (clean module boundaries → future microservice extraction); 80% test coverage target; OpenAPI as contract |
| Observability | Structured JSON logs; correlation IDs across backend ↔ AI service; health/readiness endpoints; metrics-ready (Micrometer) |
| Portability | Docker Compose single-command local boot; deployable to Railway/Render/AWS without code change (12-factor env config) |

## 10. Assumptions & Constraints

**Assumptions**
1. Blood banks/hospitals provide a staff member as tenant admin during onboarding.
2. Historical demand data is seeded synthetically (realistic generator) for AI training in the academic context; models retrain on real data as it accumulates.
3. SMS/email gateways are abstracted; dev/demo uses simulated providers (MailHog, console SMS).
4. Geolocation comes from registered addresses (geocoded) and optional browser location, not continuous GPS.

**Constraints**
1. Stack fixed per specification (React/TS, Spring Boot 3/Java 21, PostgreSQL, FastAPI/Python).
2. Single-region deployment in v1.
3. Academic timeline ≈ 16 weeks (see [roadmap.md](roadmap.md)).

## 11. Risks & Mitigations

| Risk | L | I | Mitigation |
|---|---|---|---|
| Insufficient real data for ML training | High | High | Realistic synthetic data generator with documented assumptions; backtesting harness; model registry so real-data retraining is a config change |
| AI service downtime blocks core flows | Med | High | Hard architectural rule: core blood workflows never depend on AI availability; circuit breaker + cached last-known forecasts |
| Scope creep across 6 portals + 6 AI modules + 8 dashboards | High | Med | MoSCoW priorities (feature-breakdown.md); phase gates; MVP line drawn inside each module |
| Donor privacy breach (contact exposure) | Low | Critical | Mediated-contact design; field-level authorization tests; security review in Phase 8 |
| WebSocket scale issues | Low | Med | Topic-per-tenant design; fallback to polling via React Query |
| Inventory race conditions (double reservation) | Med | High | DB-level optimistic locking + transactional reservation with status check |

## 12. Glossary

| Term | Definition |
|---|---|
| Unit | One collected bag of blood (~450 ml whole blood), the atomic inventory item |
| FEFO | First-Expiry-First-Out issuing policy |
| Compatibility expansion | Including compatible alternative groups (e.g., O− for any recipient) when exact match is short |
| Deferral | Temporary/permanent donor ineligibility (e.g., 56 days post whole-blood donation; 84 days commonly used for safety margin in some protocols — engine is configurable) |
| Camp | Organized off-site blood collection drive |
| Tenant | A registered blood bank or hospital organization on the platform |
| MAPE | Mean Absolute Percentage Error — forecast accuracy metric |

---

*Next: [Feature Breakdown](feature-breakdown.md) · [User Stories](user-stories.md) · [Roadmap](roadmap.md)*
