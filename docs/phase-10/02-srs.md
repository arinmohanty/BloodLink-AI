# Software Requirements Specification (SRS)

*Structured per IEEE Std 830. The authoritative, decomposed requirements live in
[Phase 1](../phase-1/); this SRS is the formal consolidation.*

---

## 1. Introduction

### 1.1 Purpose
This document specifies the functional and non-functional requirements for BloodLink
AI, a platform connecting donors, blood banks, hospitals, patients, and emergency
operators with AI-driven demand forecasting, shortage prediction, and donor matching.

### 1.2 Scope
See [Synopsis §4](01-synopsis.md). In scope: public website, 6 role portals, 6 AI
modules, 8 analytics dashboards, realtime layer. Out of scope (v1): native mobile,
payments, live GPS, multi-language UI, government-registry sync — each designed-for
but not built.

### 1.3 Definitions
| Term | Meaning |
|---|---|
| Unit | One collected bag of blood (~450 ml) — the atomic inventory item |
| FEFO | First-Expiry-First-Out issuing policy |
| Deferral | Temporary/permanent donor ineligibility |
| Tenant | A registered blood bank or hospital organization |
| MAPE / AUC | Forecast / classifier accuracy metrics |
| RAG | Retrieval-Augmented Generation (chatbot architecture) |

### 1.4 References
PRD, Feature Breakdown, User Stories, Architecture, Database Design, API Design
(Phases 1–2). OWASP Top 10 (2021); IEEE 830.

## 2. Overall Description

### 2.1 Product Perspective
A new, self-contained system: a React SPA over a Spring Boot modular-monolith backend
and a FastAPI ML microservice, sharing one PostgreSQL instance (schemas `core` and
`ai`). The frontend's Nginx is the public edge; backend, AI service, and database are
private.

### 2.2 Product Functions (summary)
Authentication & RBAC; donor management & eligibility; blood-bank collection, testing,
inventory, distribution; hospital requests & cross-bank availability; emergency
matching & alert waves; AI forecasting, shortage prediction, campaign generation,
chatbot; analytics; notifications; audit.

### 2.3 User Classes
Super Admin, Blood Bank Admin, Hospital Admin, Donor, Patient, Emergency Operator —
permissions per the matrix in [PRD §5](../phase-1/PRD.md).

### 2.4 Operating Environment
Modern browsers (desktop/tablet/mobile); server-side runs in Docker on Linux; deploys
to local, Railway, Render, or AWS.

### 2.5 Constraints
Fixed stack (React/TS, Spring Boot/Java 21, PostgreSQL, FastAPI/Python); single-region
v1; ~16-week academic timeline.

### 2.6 Assumptions & Dependencies
Tenant admins onboarded by Super Admin; synthetic data seeds AI training in the
academic context; SMTP/SMS gateways abstracted (simulated in dev).

## 3. Specific Requirements

### 3.1 Functional Requirements

**FR-1 Authentication & Authorization** — registration (donor/patient self-serve;
admins onboarded), login with JWT access (15 min) + rotating refresh (7 d), reuse
detection, email verification, password reset, account lockout (5 attempts → 15 min),
RBAC on every endpoint.

**FR-2 Donor Management** — demographic + medical profile, geolocation, configurable
eligibility engine (interval + screening rules), donation history, reminder scheduling,
alert consent.

**FR-3 Blood Bank Operations** — collection records; testing pipeline (5 mandatory
screens) clearing units to inventory or discarding them; unit lifecycle
(COLLECTED→TESTING→AVAILABLE→RESERVED→DISTRIBUTED | EXPIRED | DISCARDED); FEFO; expiry
job; transactional reservation.

**FR-4 Hospital Requests** — request lifecycle (PENDING→APPROVED→PARTIALLY_FULFILLED→
FULFILLED | REJECTED | CANCELLED) with priorities (ROUTINE/URGENT/CRITICAL) and SLA
timestamps; real-time cross-bank availability.

**FR-5 Emergency Response** — public + operator intake; compatibility expansion;
AI-ranked donor matching; staged alert waves; accept/decline tracking.

**FR-6 AI Services** — six versioned FastAPI modules consumed by the backend through a
circuit breaker; predictions persisted with model version.

**FR-7 Campaigns** — AI-drafted SMS/email/push content; audience segmentation;
scheduling; delivery + response tracking.

**FR-8 Analytics** — eight dashboards with export and natural-language insights.

**FR-9 Notifications** — in-app centre, transactional outbox, channel abstraction.

**FR-10 Audit** — immutable audit log of every state change; security-event log.

### 3.2 External Interface Requirements
- **UI:** responsive (360 px–4K), dark/light, WCAG 2.1 AA.
- **API:** REST `/api/v1`, RFC 7807 errors, OpenAPI documented; WebSocket `/ws` (STOMP).
- **Internal:** backend↔AI HTTP contract with per-endpoint timeouts.

### 3.3 Non-Functional Requirements
| Category | Requirement |
|---|---|
| Performance | API p95 < 500 ms; matching < 3 s @ 100k donors; dashboard load < 3 s |
| Scalability | Stateless backend (horizontal scale); independent AI scaling; pagination everywhere |
| Availability | 99.5% target; graceful AI degradation |
| Security | OWASP Top 10; BCrypt(12); JWT rotation; rate limiting; full audit |
| Privacy | Donor contact never exposed to requesters; data minimization |
| Usability | WCAG 2.1 AA; keyboard navigable |
| Maintainability | Modular monolith; 80% test coverage gate; OpenAPI contract |
| Portability | One-command Docker boot; 12-factor config; 4 deploy targets |

### 3.4 Acceptance Criteria (selected, testable)
- Emergency match returns an explainable ranked list < 3 s for a 100k-donor pool.
- Two banks cannot both reserve the same unit (concurrency-proven).
- Weekly demand-forecast MAPE ≤ 15%; donor-response AUC ≥ 0.75.
- Chatbot refuses diagnostic questions and cites KB sources.
- Anonymous/wrong-role access to protected endpoints returns 401/403 (matrix-tested).

## 4. Traceability
55 user stories ([Phase 1](../phase-1/user-stories.md)) cover all 96 must-have
features; each maps to ≥ 1 endpoint ([API Design](../phase-2/api-design.md)) and ≥ 1
test ([Testing Report](07-testing-report.md)).
