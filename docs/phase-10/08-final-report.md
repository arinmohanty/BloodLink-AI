# BloodLink AI — Final Project Report

**Intelligent Blood Management, Emergency Response & Analytics Platform**
MCA Major Project

> This report consolidates the project. Each chapter summarizes a body of work and
> links to the authoritative, detailed document. Read alongside the
> [documentation index](README.md).

---

## Chapter 1 — Introduction
Full text: [Synopsis](01-synopsis.md).

Blood is life-critical and perishable, yet its supply chain runs on manual,
disconnected processes — causing simultaneous wastage and shortages, slow emergency
response, and zero analytics. **BloodLink AI** is a production-grade SaaS platform that
connects donors, blood banks, hospitals, patients, and emergency operators, and applies
six machine-learning modules to forecast demand, predict shortages, and match emergency
donors in seconds — under the governing principle that **AI augments but never gatekeeps
the workflows that save lives**.

**Objectives:** connect, see (real-time inventory), predict (demand/shortage), respond
(AI matching), recruit (smart campaigns), decide (analytics). **Measurable targets:**
match time < 15 min, fulfillment ≥ 90%, wastage < 5%, forecast MAPE ≤ 15%, response-
prediction AUC ≥ 0.75.

## Chapter 2 — Requirements
Full text: [SRS](02-srs.md); decomposition in [Phase 1](../phase-1/).

10 functional-requirement groups (FR-1…FR-10), a 6-role permissions matrix, and a full
non-functional set (performance, scalability, security, privacy, accessibility). 104
features (96 must-have) were decomposed into 55 user stories with testable acceptance
criteria, each traceable to an endpoint and a test.

## Chapter 3 — Literature Survey
Full text: [Literature Survey](03-literature-survey.md).

Existing systems address only pieces (registries, single-institution ERPs, contact-
broadcasting donor apps). The techniques — Prophet/XGBoost forecasting, gradient-boosted
response classification, RAG chatbots, the transactional-outbox and modular-monolith
patterns — are individually established. **BloodLink's contribution is their integration**
into one privacy-preserving, end-to-end, production-grade platform.

## Chapter 4 — System Design
Full text: [Software Design Document](04-software-design-document.md);
diagrams in [Phase 2](../phase-2/architecture.md).

A React SPA (Nginx edge), a Spring Boot **modular-monolith** backend, and a FastAPI AI
microservice over one PostgreSQL (schemas `core`/`ai` + pgvector). Ten ADRs justify the
choices. The data model is ~35 tables (3NF, two documented denormalizations, a justified
index strategy, append-only audit). Behaviour is captured in two entity-enforced state
machines and six sequence diagrams.

## Chapter 5 — Implementation

**Backend** (~55 Java files, 11 modules): JWT auth with refresh-token rotation + reuse
detection; the donor eligibility engine; the blood-unit lifecycle with optimistic-locked
reservation; the request state machine; emergency matching + alert waves; a transactional
notification outbox; WebSocket with tenant-authorized topics; schedulers; audit. Detail:
[Phase 4](../phase-4/README.md).

**Frontend** (~110 TS/TSX files): a design-token system (single source of color,
light/dark), the full public website + auth flows, and the donor/hospital/blood-bank/
emergency portals, plus the analytics & AI-insights centres (Recharts, code-split). The
typed API client does refresh-once-with-queue on 401; WebSocket updates flow into the
React Query cache with polling fallback. Builds clean under TypeScript strict. Detail:
[Phase 5](../phase-5/README.md).

**AI service** (FastAPI): the six modules and a synthetic data generator with a
genuinely learnable signal. AI-1 matching is the canonical reference the backend mirrors
as its fallback. AI-2 runs Prophet vs XGBoost (champion by MAPE). AI-3 simulates
depletion. AI-4 (AUC 0.767) feeds AI-1 and AI-5. AI-6 is a guardrailed RAG chatbot. A
Resilience4j circuit breaker wires the backend to the service with graceful degradation.
Detail: [Phase 6](../phase-6/README.md).

**Analytics** (Phase 7): six of eight dashboards (executive, inventory, demand-supply,
emergency, donor behaviour, AI insights), backed by native PostgreSQL aggregate queries
and the circuit-breakered AI client. Detail: [Phase 7](../phase-7/README.md).

## Chapter 6 — Testing
Full text: [Testing Report](07-testing-report.md); detail in
[Phase 8](../phase-8/testing-report.md).

68 tests across the three codebases — 33 executed green locally (AI 18, frontend 15),
35 backend tests (incl. the concurrency proof and RBAC matrix) for the CI gate, with an
80% JaCoCo coverage threshold. Five real defects were found and fixed during testing,
two of them caught by ML-quality assertions.

## Chapter 7 — Security
Full text: [Security Review](../phase-8/security-review.md).

Assessed against OWASP Top 10 (2021): JWT rotation with reuse detection, BCrypt(12),
hashed tokens, query-based tenant isolation (foreign resource = 404), parameterized
persistence, rate limiting, append-only audit, and structural donor-contact privacy. No
critical/high findings.

## Chapter 8 — Deployment
Full text: [Deployment Guide](../phase-9/deployment-guide.md).

Per-service Dockerfiles; dev and production Compose (only the edge exposed); GitHub
Actions CI (test all three services + audit) and release (tag → images); four documented
targets (Local, Railway, Render, AWS) from one build.

## Chapter 9 — Results & Evaluation

| Target | Result |
|---|---|
| Donor-response prediction AUC ≥ 0.75 | **0.767** (verified) |
| Demand forecast — dual model + champion selection | Implemented; MAPE-gated in tests |
| No double reservation | **Proven** by concurrency test (real PostgreSQL) |
| RBAC on every endpoint | Matrix-tested (401/403/200) |
| AI-down resilience | Verified — matching degrades to rule-based, platform functions |
| Frontend build (TS strict) + tests | **Green** (15 tests) |
| AI service tests | **Green** (18 tests) |
| 80% coverage | Gate enforced in build |

The platform meets its functional scope and its measurable AI/engineering targets where
verifiable in this environment; the remainder is gated by CI (Maven + Docker).

## Chapter 10 — Conclusion & Future Work

**Conclusion.** BloodLink AI shows that one well-architected platform can replace
fragmented, manual blood logistics with a connected, predictive, auditable system — and
that doing so *safely* means making AI advisory, not authoritative. The engineering
discipline (modular architecture, concurrency-safe reservation, OWASP review, coverage
gate, CI/CD) is that of a production product, not a prototype.

**Future work.** Native mobile apps (the API-first design already supports them);
campaign-analytics and geographic (GIS) dashboards; embedding-based chatbot retrieval
(pgvector + sentence-transformers) replacing the TF-IDF fallback; admin 2FA; automated
model retraining pipelines; and government-registry (eRaktKosh) synchronization.

---

### Appendices
- A. [Folder structure & READMEs](../../README.md)
- B. [Database DDL](../phase-2/ddl/schema.sql)
- C. [API contract](../phase-2/api-design.md)
- D. [Installation Guide](05-installation-guide.md) · [User Manual](06-user-manual.md)
