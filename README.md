# BloodLink AI

**Intelligent Blood Management, Emergency Response & Analytics Platform**

A production-grade healthcare SaaS platform connecting donors, blood banks, hospitals, patients, and emergency response teams — with AI-powered demand forecasting, shortage prediction, donor matching, and enterprise analytics.

> MCA Major Project · Built like a startup, documented like an enterprise.

---

## Platform at a Glance

| Layer | Technology |
|---|---|
| Frontend | React 18 · TypeScript · Vite · TailwindCSS · ShadCN UI · React Query · Recharts |
| Backend | Java 21 · Spring Boot 3 · Spring Security · JWT · Spring Data JPA |
| Database | PostgreSQL 16 |
| AI Service | Python 3.12 · FastAPI · Scikit-Learn · XGBoost · Prophet |
| Realtime | WebSocket (STOMP over Spring) |
| DevOps | Docker · Docker Compose |
| Docs | Swagger / OpenAPI 3 |

## Repository Layout (target)

```
bloodlink-ai/
├── docs/                  # All project documentation, phase by phase
│   ├── phase-1/           # PRD, Feature Breakdown, User Stories, Roadmap   ← YOU ARE HERE
│   ├── phase-2/           # Architecture, Database Design, API Design
│   ├── phase-3/           # UI/UX, Wireframes, Component Hierarchy
│   └── ...
├── backend/               # Spring Boot 3 modular monolith
├── frontend/              # React + TypeScript SPA
├── ai-service/            # FastAPI ML microservice
├── infra/                 # Dockerfiles, docker-compose, env templates
└── README.md
```

## Development Phases

| Phase | Deliverable | Status |
|---|---|---|
| 1 | PRD · Feature Breakdown · User Stories · Roadmap | ✅ Complete |
| 2 | System Architecture · Database Design · API Design | ✅ Complete |
| 3 | UI/UX Design · Wireframes · Component Hierarchy | ✅ Complete |
| 4 | Backend Development | ✅ Complete |
| 5 | Frontend Development | ✅ Complete (core portals; analytics in P7) |
| 6 | AI Module Development | ✅ Complete (all 6 modules + circuit-breaker integration) |
| 7 | Analytics Dashboards | ✅ Complete (6 of 8; campaign+geo deferred) |
| 8 | Testing | ✅ Complete (33/33 verified; 35 backend written) |
| 9 | Deployment | ✅ Complete (prod compose, CI/CD, 4-platform guide) |
| 10 | Final Documentation | ✅ Complete (full MCA report pack) |

## Phase 1 Documents

- [Product Requirements Document](docs/phase-1/PRD.md)
- [Feature Breakdown](docs/phase-1/feature-breakdown.md)
- [User Stories](docs/phase-1/user-stories.md)
- [Roadmap](docs/phase-1/roadmap.md)

## Phase 2 Documents

- [System Architecture](docs/phase-2/architecture.md) — ADRs, HLD/LLD, state machines, 6 sequence diagrams, deployment & edge design
- [Database Design](docs/phase-2/database-design.md) — ER diagrams, table catalog, index strategy
- [PostgreSQL DDL](docs/phase-2/ddl/schema.sql) — executable schema (Flyway `V1__init.sql` in Phase 4)
- [REST API Design](docs/phase-2/api-design.md) — conventions, error model, full endpoint catalog, DTO standards, AI-service contract

## Phase 3 Documents

- [Design System](docs/phase-3/design-system.md) — tokens, dark/light palettes, typography, status-color semantics, chart theme, a11y standard
- [Wireframes](docs/phase-3/wireframes.md) — all 17 pages with mobile notes and cross-cutting UI rules
- [Component Hierarchy](docs/phase-3/component-hierarchy.md) — folder structure, component tree, role navigation maps, data-layer patterns, breakpoints

## Phase 4 — Backend (complete)

- [Phase 4 notes](docs/phase-4/README.md) — structure, run instructions, design decisions, demo flow, known gaps
- Code: [backend/](backend/) · Infra: [infra/](infra/)
- Modules: auth · donor (+ eligibility engine) · bloodbank (collection→testing→inventory, FEFO, optimistic-lock reservation) · request (state machine) · emergency (rule-based matching + alert waves) · notification (transactional outbox) · ws (STOMP + tenant authz) · public (+ rate limiting) · audit · schedulers

## Phase 5 — Frontend (complete)

- [Phase 5 notes](docs/phase-5/README.md) — structure, design decisions, what's real vs placeholder
- Code: [frontend/](frontend/) — ✅ builds clean (TS strict, 1749 modules) and tests pass on this machine
- Done: design system, providers, typed API client, role-guarded router, full public site + auth, and the donor / hospital / blood-bank / emergency portals (incl. the approve-with-409-recovery dialog and the AI match panel). Analytics & AI-insights dashboards land in Phase 7; campaigns UI in Phase 6.

## Phase 6 — AI Service (complete)

- [Phase 6 notes](docs/phase-6/README.md) — all six modules, design decisions, verification
- Code: [ai-service/](ai-service/) — ✅ **13/13 tests pass** on this machine (AI-4 AUC 0.767)
- All six modules built: AI-1 matching · AI-2 demand (Prophet+XGBoost) · AI-3 shortage · AI-4 response (XGBoost) · AI-5 campaign generator · AI-6 RAG chatbot. Backend `AiClient` with a Resilience4j circuit breaker enriches emergency matching with AI-4 probabilities and degrades to rule-only ranking when AI is down.

## Phase 7 — Analytics (complete)

- [Phase 7 notes](docs/phase-7/README.md) — eight-dashboard mapping, design decisions, deferrals
- Frontend: 5-tab Analytics Center + AI Insights Center, Recharts (theme-aware, code-split) — ✅ builds clean, 136 KB gzipped main bundle
- Backend: `analytics` module (native PostgreSQL aggregate queries) + `/ai/insights` and `/ai/forecasts` over the circuit-breakered AI client. 6 of 8 dashboards built; campaign + geographic deferred (data/GIS not in v1 scope).

## Phase 8 — Testing & Hardening (complete)

- [Testing report](docs/phase-8/testing-report.md) · [Security review (OWASP)](docs/phase-8/security-review.md)
- **33/33 tests green on this machine** (AI 18, frontend 15); **35 backend tests written** (concurrency proof, RBAC matrix, state machines) for Maven+Docker.
- JaCoCo 80% coverage gate in the build; OWASP Top 10 reviewed against implemented controls; 5 real defects found & fixed by the suites.

## Phase 9 — Deployment (complete)

- [Deployment guide](docs/phase-9/deployment-guide.md) — Local · Railway · Render · AWS, with post-deploy checklist
- Production compose (only the edge exposed + nightly pg-backup), GitHub Actions CI (test all three services + audit) and release (tag → images to GHCR), `.dockerignore`s, prod env template, and a Makefile. All compose/workflow YAML validated.

## Phase 10 — Documentation (complete)

- [MCA report pack](docs/phase-10/) — Synopsis, SRS (IEEE 830), Literature Survey, Software Design Document, Installation Guide, User Manual, Testing Report, and the consolidated [Final Project Report](docs/phase-10/08-final-report.md).
- The report pack links into the phase-by-phase engineering docs rather than duplicating them.

---

## Project status: all 10 phases complete ✅

A startup-grade healthcare platform built phase by phase like a professional engineering
project — design-first, then a Spring Boot modular-monolith backend, a React/TypeScript
SPA, a FastAPI ML service with six AI modules, an analytics centre, a tested and
security-reviewed codebase, container/CI deployment, and a full MCA documentation pack.
Verified locally where the toolchain allowed (frontend build + 15 tests; AI service 18
tests including the AUC and chatbot-guardrail thresholds); the backend's 35 tests and
80% coverage gate run in CI under Maven + Docker.
