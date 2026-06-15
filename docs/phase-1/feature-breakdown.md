# BloodLink AI — Feature Breakdown

Decomposition of the PRD into epics and features with MoSCoW priority and build-phase mapping.

**Priority key**: 🟥 Must · 🟧 Should · 🟨 Could · ⬜ Won't (v1)
**Phase** refers to the build phase in [roadmap.md](roadmap.md).

---

## EPIC E1 — Platform Foundation & Authentication

| ID | Feature | Priority | Phase | Notes |
|---|---|---|---|---|
| E1-F1 | Monorepo scaffolding (backend, frontend, ai-service, infra) | 🟥 | 4 | Docker Compose boots full stack |
| E1-F2 | User registration (role-aware: donor, patient self-serve; admins via onboarding) | 🟥 | 4 | |
| E1-F3 | Login with JWT access token (15 min) | 🟥 | 4 | |
| E1-F4 | Refresh token rotation + revocation list | 🟥 | 4 | Reuse detection invalidates family |
| E1-F5 | Email verification (token link) | 🟥 | 4 | MailHog in dev |
| E1-F6 | Password reset flow | 🟥 | 4 | Single-use, expiring token |
| E1-F7 | RBAC — 6 roles, permissions matrix enforcement | 🟥 | 4 | Method-level `@PreAuthorize` |
| E1-F8 | Account lockout after failed attempts + rate limiting | 🟥 | 4 | Bucket4j |
| E1-F9 | Audit logging interceptor (all state changes) | 🟥 | 4 | Immutable append-only table |
| E1-F10 | Security event log (logins, failures, denials) | 🟥 | 4 | |
| E1-F11 | Global exception handling + RFC 7807 problem responses | 🟥 | 4 | |
| E1-F12 | Swagger/OpenAPI docs for all endpoints | 🟥 | 4 | Springdoc |
| E1-F13 | 2FA (TOTP) for admin roles | 🟨 | 9 | Stretch |

## EPIC E2 — Public Website

| ID | Feature | Priority | Phase | Notes |
|---|---|---|---|---|
| E2-F1 | Landing page (hero, overview, features, AI capabilities, live stats, stories, testimonials, CTA, footer) | 🟥 | 5 | Live stats via public stats API |
| E2-F2 | About Us / Services / Contact pages | 🟥 | 5 | |
| E2-F3 | How Blood Donation Works (guide) | 🟥 | 5 | CMS-style markdown content |
| E2-F4 | Blood Compatibility Guide (interactive matrix) | 🟥 | 5 | Donor↔recipient visual |
| E2-F5 | Public Eligibility Checker (quiz → verdict, no login) | 🟥 | 5 | Same rules engine as donor portal |
| E2-F6 | FAQ page | 🟥 | 5 | Feeds chatbot KB |
| E2-F7 | Blog (list + article) | 🟧 | 5 | Markdown-driven |
| E2-F8 | Public Emergency Blood Request form | 🟥 | 5 | Creates PATIENT-origin request; CAPTCHA + rate limit |
| E2-F9 | Login / Register / Forgot Password pages | 🟥 | 5 | |
| E2-F10 | Dark/light mode, responsive shell, accessibility pass | 🟥 | 5 | Applies to all portals |

## EPIC E3 — Donor Portal

| ID | Feature | Priority | Phase | Notes |
|---|---|---|---|---|
| E3-F1 | Donor dashboard (eligibility status, next eligible date, impact stats, alerts) | 🟥 | 5 | |
| E3-F2 | Profile & medical info management | 🟥 | 5 | Blood group, location, consent flags |
| E3-F3 | Eligibility calculator (interval rules + screening questions) | 🟥 | 4/5 | Configurable rule engine in backend |
| E3-F4 | Donation history timeline | 🟥 | 5 | Synced from blood bank records |
| E3-F5 | Donation reminders (eligible-again notifications) | 🟥 | 4 | Scheduled job + notification |
| E3-F6 | Nearby donation camps (list + distance) | 🟥 | 5 | Map view 🟨 |
| E3-F7 | Blood request alerts — accept / decline with one tap | 🟥 | 5 | Feeds AI-4 response history |
| E3-F8 | Notification center + preferences | 🟥 | 5 | |
| E3-F9 | AI chatbot widget | 🟥 | 6 | RAG (AI-6) |
| E3-F10 | Donor badges / gamification | 🟨 | 9 | Stretch |

## EPIC E4 — Blood Bank Portal

| ID | Feature | Priority | Phase | Notes |
|---|---|---|---|---|
| E4-F1 | Blood bank dashboard (stock by group, expiring units, pending requests, shortage risk) | 🟥 | 5 | |
| E4-F2 | Donor management (register walk-ins, search, view history) | 🟥 | 4/5 | |
| E4-F3 | Blood collection recording (donor + camp + bag ID) | 🟥 | 4/5 | Creates unit in `COLLECTED` |
| E4-F4 | Blood testing workflow (record results → clear or discard) | 🟥 | 4/5 | Unit enters inventory only when cleared |
| E4-F5 | Inventory management — unit lifecycle, statuses, FEFO list | 🟥 | 4/5 | Optimistic locking |
| E4-F6 | Expiry tracking + automated expiry job + alerts | 🟥 | 4 | Nightly scheduler |
| E4-F7 | Unit reservation against approved requests | 🟥 | 4/5 | Transactional |
| E4-F8 | Distribution / issue to hospital (with handover record) | 🟥 | 4/5 | |
| E4-F9 | Request inbox — approve / reject / partially fulfill hospital requests | 🟥 | 5 | |
| E4-F10 | Donation camp management (create, schedule, publish) | 🟥 | 5 | |
| E4-F11 | Campaign management (create, AI-generate, schedule, track) | 🟥 | 6 | Uses AI-5 |
| E4-F12 | Blood bank analytics (collections, wastage, fulfillment) | 🟥 | 7 | |
| E4-F13 | Inter-bank transfer requests | 🟨 | 9 | Stretch |

## EPIC E5 — Hospital Portal

| ID | Feature | Priority | Phase | Notes |
|---|---|---|---|---|
| E5-F1 | Hospital dashboard (open requests, SLA status, nearby availability) | 🟥 | 5 | |
| E5-F2 | Create blood request (group, component, units, priority, needed-by) | 🟥 | 4/5 | |
| E5-F3 | Emergency request (CRITICAL priority → triggers AI matching + alerts) | 🟥 | 5/6 | |
| E5-F4 | Cross-bank availability view (real-time, aggregate level) | 🟥 | 5 | Unit-level details stay with bank |
| E5-F5 | Request tracking timeline (every status transition timestamped) | 🟥 | 5 | WebSocket live updates |
| E5-F6 | Hospital analytics (request volume, fulfillment %, avg time) | 🟥 | 7 | |
| E5-F7 | Notification center | 🟥 | 5 | Shared component |

## EPIC E6 — Emergency Response Center

| ID | Feature | Priority | Phase | Notes |
|---|---|---|---|---|
| E6-F1 | Operator console — rapid request intake form | 🟥 | 5 | Optimized for phone-call workflow |
| E6-F2 | Live request board (kanban by status, auto-refresh via WebSocket) | 🟥 | 5 | |
| E6-F3 | AI donor matching trigger + ranked results with score breakdown | 🟥 | 6 | AI-1 |
| E6-F4 | Donor alert fan-out (top-N, staged waves) + response tracking | 🟥 | 6 | Wave 2 auto-fires if wave 1 under-responds |
| E6-F5 | Compatibility expansion suggestions (e.g., offer O− when B− absent) | 🟥 | 6 | Rules-based |
| E6-F6 | Escalation workflow (widen radius, notify admins) | 🟧 | 6 | |
| E6-F7 | Emergency KPIs (match time, fulfillment time, success rate) | 🟥 | 7 | |

## EPIC E7 — Super Admin Portal

| ID | Feature | Priority | Phase | Notes |
|---|---|---|---|---|
| E7-F1 | Global dashboard (platform-wide KPIs) | 🟥 | 7 | |
| E7-F2 | User management (search, activate/deactivate, role assignment) | 🟥 | 5 | |
| E7-F3 | Blood bank onboarding & management | 🟥 | 5 | Verification workflow |
| E7-F4 | Hospital onboarding & management | 🟥 | 5 | |
| E7-F5 | AI monitoring (model versions, prediction volume, accuracy drift) | 🟥 | 6/7 | |
| E7-F6 | Campaign monitoring (all tenants) | 🟧 | 7 | |
| E7-F7 | Audit log viewer (filter, search, export) | 🟥 | 5 | |
| E7-F8 | Security log viewer | 🟥 | 5 | |
| E7-F9 | Reports & export center (CSV/PDF, scheduled reports 🟨) | 🟥 | 7 | |

## EPIC E8 — AI Modules

| ID | Feature | Priority | Phase | Notes |
|---|---|---|---|---|
| E8-F1 | AI service scaffold (FastAPI, versioned endpoints, model registry, health) | 🟥 | 6 | |
| E8-F2 | Synthetic data generator (donors, donations, requests with seasonality) | 🟥 | 6 | Documented assumptions; powers demos + training |
| E8-F3 | **AI-1** Emergency donor matching (weighted scoring + explanation) | 🟥 | 6 | |
| E8-F4 | **AI-2** Demand prediction — Prophet model | 🟥 | 6 | Weekly/monthly/quarterly |
| E8-F5 | **AI-2** Demand prediction — XGBoost challenger + accuracy comparison | 🟥 | 6 | Backtest report |
| E8-F6 | **AI-3** Shortage forecasting (depletion simulation, risk levels, alerts) | 🟥 | 6 | |
| E8-F7 | **AI-4** Donor response prediction (XGBoost classifier + confidence) | 🟥 | 6 | |
| E8-F8 | **AI-5** Smart campaign generator (SMS/email/push copy + audience) | 🟥 | 6 | |
| E8-F9 | **AI-6** RAG chatbot (KB → embeddings → vector store → grounded answers) | 🟥 | 6 | pgvector; safety guardrails |
| E8-F10 | Prediction persistence + model-version tagging | 🟥 | 6 | Enables drift monitoring |
| E8-F11 | Scheduled retraining pipeline | 🟨 | 9 | Manual retrain endpoint in v1 |

## EPIC E9 — Analytics & Tracking Center

| ID | Feature | Priority | Phase | Notes |
|---|---|---|---|---|
| E9-F1 | Executive dashboard + AI recommendations feed | 🟥 | 7 | |
| E9-F2 | Blood inventory dashboard (pie/bar/line/heatmap) | 🟥 | 7 | |
| E9-F3 | Demand vs supply dashboard (daily→yearly) | 🟥 | 7 | |
| E9-F4 | Geographic analytics (density, availability by region) | 🟥 | 7 | Choropleth-ready; GIS hooks |
| E9-F5 | Emergency response dashboard (KPIs from E6) | 🟥 | 7 | |
| E9-F6 | AI insights dashboard + natural-language insight feed | 🟥 | 7 | "AB− critical within 5 days" |
| E9-F7 | Campaign analytics (sent/open/click/registrations/donations) | 🟥 | 7 | |
| E9-F8 | Donor behavior analytics (active/inactive, frequency, retention) | 🟥 | 7 | Cohort retention 🟧 |
| E9-F9 | Export (CSV/PDF) on every dashboard | 🟥 | 7 | |

## EPIC E10 — Realtime & Notifications

| ID | Feature | Priority | Phase | Notes |
|---|---|---|---|---|
| E10-F1 | WebSocket infrastructure (STOMP, JWT handshake, tenant topics) | 🟥 | 4 | |
| E10-F2 | Live inventory + request-status push | 🟥 | 5 | |
| E10-F3 | Emergency alert push (donor + operator channels) | 🟥 | 6 | |
| E10-F4 | Notification service — outbox pattern, channel abstraction (in-app/email/SMS/push) | 🟥 | 4 | Simulated SMS in dev |
| E10-F5 | Notification center UI (read/unread, filters, preferences) | 🟥 | 5 | Shared across portals |

## EPIC E11 — DevOps, Testing, Documentation

| ID | Feature | Priority | Phase | Notes |
|---|---|---|---|---|
| E11-F1 | Dockerfiles (backend, frontend, ai-service) + Compose (with Postgres, MailHog) | 🟥 | 4→9 | |
| E11-F2 | Environment configuration (12-factor, `.env` templates) | 🟥 | 4 | |
| E11-F3 | Seed data scripts (demo tenants, donors, inventory) | 🟥 | 4 | |
| E11-F4 | Unit + integration tests, backend (JUnit 5, Testcontainers) | 🟥 | 8 | ≥80% on service layer |
| E11-F5 | Frontend tests (Vitest + React Testing Library) | 🟥 | 8 | |
| E11-F6 | AI service tests (pytest, model regression tests) | 🟥 | 8 | |
| E11-F7 | API tests (REST Assured / Postman collection) | 🟥 | 8 | |
| E11-F8 | Security tests (authz matrix tests, OWASP checks) | 🟥 | 8 | |
| E11-F9 | CI/CD pipeline recommendation (GitHub Actions) | 🟧 | 9 | |
| E11-F10 | Deployment guides (local, Railway, Render, AWS) | 🟥 | 9 | |
| E11-F11 | MCA documentation pack (synopsis, SRS, literature survey, SDD, install guide, user manual, testing report, final report) | 🟥 | 10 | |

---

## Feature Count Summary

| Epic | Must | Should | Could | Total |
|---|---|---|---|---|
| E1 Foundation & Auth | 12 | 0 | 1 | 13 |
| E2 Public Website | 9 | 1 | 0 | 10 |
| E3 Donor Portal | 9 | 0 | 1 | 10 |
| E4 Blood Bank Portal | 12 | 0 | 1 | 13 |
| E5 Hospital Portal | 7 | 0 | 0 | 7 |
| E6 Emergency Center | 6 | 1 | 0 | 7 |
| E7 Super Admin | 8 | 1 | 0 | 9 |
| E8 AI Modules | 10 | 0 | 1 | 11 |
| E9 Analytics | 9 | 0 | 0 | 9 |
| E10 Realtime & Notifications | 5 | 0 | 0 | 5 |
| E11 DevOps/Test/Docs | 9 | 1 | 0 | 10 |
| **Total** | **96** | **4** | **4** | **104** |

The MVP demo line = all 🟥 Must features. 🟨 Could items are documented stretch goals that strengthen the viva but are not on the critical path.
