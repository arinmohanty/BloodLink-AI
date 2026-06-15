# Software Design Document (SDD)

The consolidated design view. The detailed diagrams (Mermaid HLD/LLD, six sequence
diagrams, ER diagrams, state machines, class diagram) live in
[Phase 2 Architecture](../phase-2/architecture.md) and
[Database Design](../phase-2/database-design.md); this document summarizes and cross-
references them.

---

## 1. Design Goals
Safety (blood logistics never blocked by AI), correctness (no double reservation),
privacy (mediated donor contact), maintainability (clean module boundaries), and
scalability without redesign (stateless, 12-factor).

## 2. Architectural Design

### 2.1 High-Level Architecture
Three deployables over one PostgreSQL: a **React SPA** (served by an Nginx edge that
also proxies the API), a **Spring Boot modular-monolith backend**, and a **FastAPI AI
microservice**. The edge is the only public surface. Full diagram:
[architecture §2](../phase-2/architecture.md).

### 2.2 Key Architectural Decisions (ADRs)
Modular monolith (not microservices); separate Python AI service; **AI advisory & non-
blocking** (circuit breaker + rule fallback); single DB / two schemas; Nginx edge; JWT
access + rotating refresh; STOMP WebSocket with polling fallback; transactional outbox;
optimistic locking. Rationale and rejected alternatives: [architecture §1](../phase-2/architecture.md).

### 2.3 Backend Module Design
Package-per-module: `common`, `config`, `auth`, `donor`, `bloodbank`, `request`,
`emergency`, `campaign`, `notification`, `analytics`, `ai`, `audit`, `ws`. Modules
depend only on `common` and other modules' service interfaces; `audit` and
`notification` are write-only sinks. Boundaries are intended to be ArchUnit-enforced.

## 3. Data Design
~35 tables across `core` and `ai` schemas, 3NF with two documented denormalizations
(`donors.last_donation_date`, `blood_requests.units_fulfilled`). UUID PKs; status
enums as VARCHAR+CHECK; append-only audit/security/history tables; a justified index
strategy where each index names the query path it serves; a partial-unique index
guaranteeing one active reservation per unit. Full catalog + ER diagrams:
[database design](../phase-2/database-design.md); executable DDL:
[schema.sql](../phase-2/ddl/schema.sql).

## 4. Component & Interface Design

### 4.1 REST API
`/api/v1`, URI-versioned, ~90 endpoints across 10 groups, RFC 7807 error model,
pagination envelope, idempotency keys, correlation IDs. Full catalog:
[API design](../phase-2/api-design.md).

### 4.2 Backend ↔ AI Contract
Internal HTTP with per-endpoint timeouts (match 3 s, forecast 2 s, chat 10 s) and a
Resilience4j circuit breaker; every call returns Optional with a fallback so the
backend degrades rather than fails.

### 4.3 Realtime
STOMP topics: `tenant.{id}.requests`, `tenant.{id}.inventory`, `emergency.board`, and
per-user notification queues — authorized server-side at SUBSCRIBE.

## 5. Behavioural Design

### 5.1 State Machines
- **Blood unit:** COLLECTED→TESTING→AVAILABLE→RESERVED→DISTRIBUTED, with EXPIRED/
  DISCARDED branches — enforced on the entity ([architecture §3.3](../phase-2/architecture.md)).
- **Blood request:** PENDING→APPROVED→PARTIALLY_FULFILLED→FULFILLED, with REJECTED/
  CANCELLED — transition map on the entity ([architecture §3.2](../phase-2/architecture.md)).

### 5.2 Key Sequences (in Phase 2)
Emergency matching + alert waves; request approve→reserve→distribute with optimistic-
lock conflict; login + refresh rotation with reuse detection; unit collection→expiry;
campaign generation; chatbot RAG. Diagrams: [architecture §4](../phase-2/architecture.md).

## 6. AI Module Design

| Module | Technique | Key design point |
|---|---|---|
| AI-1 Matching | Weighted scoring + factor breakdown | Explainable; canonical reference mirrored by the backend's fallback |
| AI-2 Demand | Prophet vs XGBoost | Champion by backtest MAPE; Prophet guarded import |
| AI-3 Shortage | Depletion simulation | Days-until-shortage from forecast + expiry |
| AI-4 Response | XGBoost classifier | AUC 0.767; probability feeds AI-1 |
| AI-5 Campaign | Template + audience query | Returns structured AudienceCriteria, not just copy |
| AI-6 Chatbot | RAG (TF-IDF / pgvector) | Guardrail before retrieval; extractive, cited answers |

Detail + verification: [Phase 6](../phase-6/README.md).

## 7. UI/UX Design
Design system with light/dark token sets (single source of color), canonical
status→color mapping, color-blind-safe blood-group palette, WCAG 2.1 AA checklist.
Component hierarchy (feature-sliced), per-role navigation, data-layer rules (WebSocket
→ React Query cache, polling fallback). Detail: [Phase 3](../phase-3/).

## 8. Security Design
JWT filter chain → method-level `@PreAuthorize` from the permissions matrix; tenant
isolation by token-derived id (foreign resource = 404); BCrypt(12); hashed refresh/
reset tokens; rate limiting; append-only audit. OWASP Top 10 mapping:
[security review](../phase-8/security-review.md).

## 9. Deployment Design
Per-service Dockerfiles; dev and production Compose (only the edge exposed); GitHub
Actions CI/CD; four deploy targets. Detail: [Phase 9](../phase-9/deployment-guide.md).

## 10. Scalability Design
Stateless backend (N replicas behind the edge); read replica for analytics; STOMP
relay (RabbitMQ) for multi-instance WebSocket; module extraction along existing seams.
Pressure-point table: [architecture §9](../phase-2/architecture.md).
