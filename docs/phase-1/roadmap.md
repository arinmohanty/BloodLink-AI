# BloodLink AI — Roadmap

A 16-week plan mapping the 10 mandated phases onto a realistic MCA-major-project timeline, with milestones, dependencies, and exit criteria per phase. Dates assume a start of **Mon 15 June 2026**.

---

## Timeline Overview

```mermaid
gantt
    title BloodLink AI — 16-Week Delivery Plan
    dateFormat  YYYY-MM-DD
    section Design
    P1 PRD & Stories            :done, p1, 2026-06-15, 5d
    P2 Architecture, DB, API    :p2, 2026-06-22, 10d
    P3 UI/UX & Wireframes       :p3, 2026-06-29, 10d
    section Build
    P4 Backend Core             :p4, 2026-07-06, 21d
    P5 Frontend Portals         :p5, 2026-07-20, 21d
    P6 AI Modules               :p6, 2026-08-03, 21d
    P7 Analytics Dashboards     :p7, 2026-08-24, 10d
    section Harden & Ship
    P8 Testing & Hardening      :p8, 2026-09-07, 10d
    P9 Deployment               :p9, 2026-09-21, 5d
    P10 Documentation           :p10, 2026-09-21, 14d
```

Phases overlap deliberately: P3 starts while P2 finishes (wireframes don't need final API DTOs); P5 starts once P4's auth + core APIs are stable; P10 documentation runs alongside P9.

---

## Phase Details

### Phase 1 — Product Definition ✅ (Week 1)
**Deliverables**: PRD · Feature Breakdown (104 features, MoSCoW) · 55 User Stories with acceptance criteria · this Roadmap.
**Exit criteria**: scope frozen for v1; permissions matrix approved; KPIs defined. **Status: complete.**

### Phase 2 — System Architecture, Database & API Design (Weeks 2–3)
**Deliverables**
- High-level architecture (modular monolith + AI microservice + SPA) and low-level design
- Component, deployment, sequence (6 key flows), and class diagrams — Mermaid
- API gateway / edge design (routing, rate limiting, CORS, JWT filter chain)
- Complete ER diagram, normalized schema (3NF), PostgreSQL DDL with FKs, constraints, index strategy
- Audit, activity-log, and notification-log table design
- REST API contract: every endpoint, DTOs, validation rules, RFC 7807 error model, OpenAPI skeleton

**Exit criteria**: DDL runs clean on PostgreSQL 16; every Must feature maps to ≥ 1 endpoint; sequence diagrams exist for emergency matching, request fulfillment, token refresh, unit lifecycle, campaign send, chatbot RAG flow.

### Phase 3 — UI/UX Design (Weeks 3–4, overlaps P2)
**Deliverables**: design system (tokens, dark/light palettes, typography) · low-fi wireframes for all 17 pages · component hierarchy (ShadCN-based) · navigation maps per role · responsive breakpoint strategy · accessibility checklist.
**Exit criteria**: every user story has a screen home; shared component inventory agreed (tables, charts, notification center, status badges).

### Phase 4 — Backend Development (Weeks 4–6)
**Scope**: project scaffold, Flyway migrations, auth (JWT + refresh rotation, verification, reset), RBAC enforcement, donor/blood-bank/hospital/request/inventory modules, eligibility rule engine, schedulers (expiry, reminders), WebSocket infra, notification outbox, audit interceptor, Swagger, seed data, Docker Compose.
**Milestone M1 (end W6)**: full stack boots with one command; Postman collection demonstrates the complete request→reserve→distribute flow with RBAC.
**Exit criteria**: integration tests green on Testcontainers; concurrency test proves no double reservation.

### Phase 5 — Frontend Development (Weeks 6–9, overlaps P4)
**Scope**: app shell (routing, auth guards, theme, layout), public website (all pages), donor portal, hospital portal, blood bank portal, emergency console, super-admin screens, notification center, WebSocket client with polling fallback.
**Milestone M2 (end W9)**: end-to-end demo — donor registers → bank records donation → hospital raises request → bank fulfills → all parties see live updates.
**Exit criteria**: responsive at 360/768/1024/1440; dark + light mode; role-guarded routing tested.

### Phase 6 — AI Module Development (Weeks 8–11, overlaps P5)
**Scope**: FastAPI service + model registry, synthetic data generator, AI-1 matching, AI-2 Prophet + XGBoost with comparison report, AI-3 shortage simulation, AI-4 response classifier, AI-5 campaign generator, AI-6 RAG chatbot (pgvector), Spring↔FastAPI integration with circuit breaker, prediction persistence.
**Milestone M3 (end W11)**: emergency request triggers live AI-ranked donor list with explanations; forecast charts render in-app; chatbot answers grounded KB questions.
**Exit criteria**: AI-2 MAPE ≤ 15% weekly on synthetic holdout; AI-4 AUC ≥ 0.75; platform fully usable with AI service stopped.

### Phase 7 — Analytics & Tracking Center (Weeks 11–12)
**Scope**: 8 dashboards (executive, inventory, demand-vs-supply, geographic, emergency, AI insights, campaign, donor behavior), aggregate query layer (views/materialized views), natural-language insight feed, CSV/PDF export.
**Milestone M4 (end W12)**: full analytics walkthrough per role.
**Exit criteria**: dashboards < 3 s initial load on seeded data; every dashboard exports.

### Phase 8 — Testing & Hardening (Weeks 13–14)
**Scope**: coverage push to ≥ 80% (backend service layer, AI service, frontend components), full RBAC matrix test suite, API tests, security pass (OWASP Top 10 checklist, dependency scan, rate-limit verification, authz fuzzing), performance smoke (matching < 3 s @ 100k donors), bug triage & fix.
**Exit criteria**: zero critical/high bugs open; coverage report ≥ 80%; security checklist signed off; testing report drafted.

### Phase 9 — Deployment (Week 15)
**Scope**: production Dockerfiles (multi-stage), hardened Compose, env templates, deployment guides + execution for local · Railway · Render · AWS (EC2/ECS pattern), CI/CD pipeline (GitHub Actions: build → test → image → deploy), demo environment with seeded data.
**Exit criteria**: public demo URL live; cold-start-to-running documented and reproducible.

### Phase 10 — Documentation (Weeks 15–16, overlaps P9)
**Deliverables**: Project Synopsis · SRS (IEEE 830 style) · Literature Survey · Software Design Document · Installation Guide · User Manual (per role, with screenshots) · Testing Report · Final MCA Project Report (consolidated) · viva presentation deck.
**Exit criteria**: report pack complete and internally consistent with the built system.

---

## Milestone Summary

| Milestone | Week | Proof |
|---|---|---|
| M0 — Scope frozen | 1 | Phase 1 docs (this folder) |
| M1 — Backend core live | 6 | One-command boot + full request lifecycle via API |
| M2 — End-to-end web demo | 9 | Multi-role live walkthrough |
| M3 — AI integrated | 11 | AI matching, forecasts, chatbot in product |
| M4 — Analytics complete | 12 | 8 dashboards, exports |
| M5 — Hardened | 14 | ≥80% coverage, security sign-off |
| M6 — Deployed | 15 | Public demo URL |
| M7 — Submission ready | 16 | Full MCA documentation pack |

## Dependency Rules

1. P4 (backend) needs P2's DDL + API contract — never code against an undesigned schema.
2. P5 (frontend) needs P4 auth + at least donor/request APIs; remaining APIs land incrementally.
3. P6 (AI) needs P4's data model and the synthetic generator; AI integration needs P4's circuit-breaker client.
4. P7 (analytics) needs P4–P6 data flowing; it is last in the build chain by design.
5. P8 gates P9: no deployment of unhardened code.

## Standing Risks Watched Per Phase

| Phase | Watch item | Trigger → action |
|---|---|---|
| P4 | Module sprawl in the monolith | Any cross-module entity reference → architecture review |
| P5 | Portal duplication | Same UI built twice → extract shared component immediately |
| P6 | Model accuracy below threshold | MAPE > 15% after tuning → document honestly, add features (holidays/camps), compare in report |
| P7 | Slow dashboard queries | > 3 s → materialized view + refresh schedule |
| P8 | Coverage gaming | Coverage met but assertions weak → mutation-testing spot checks |

---

*Phase 1 is complete. Next deliverable: Phase 2 — System Architecture, Database Design, API Design.*
