# Project Synopsis

**Project Title:** BloodLink AI — Intelligent Blood Management, Emergency Response & Analytics Platform
**Degree:** Master of Computer Applications (MCA) — Major Project
**Domain:** Healthcare Logistics · Applied Machine Learning · Enterprise SaaS

---

## 1. Introduction

Blood is a perishable, life-critical resource that cannot be manufactured — it can
only be donated. Yet in most regions the blood supply chain still runs on phone
calls, paper registers, and informal messaging groups. Hospitals discover shortages
at the moment of need; blood banks discard expired units while neighbouring districts
face deficits; willing donors are never contacted because no system knows who they
are, where they are, or whether they are currently eligible.

**BloodLink AI** is a production-grade, multi-tenant SaaS platform that digitizes and
intelligently optimizes this entire chain — from donor recruitment and blood
collection, through testing and inventory management, to hospital fulfillment and
emergency response — augmented by six machine-learning modules that forecast demand,
predict shortages, and match emergency donors in seconds.

## 2. Problem Statement

The current blood-logistics process suffers from: (a) no real-time visibility of stock
across blood banks; (b) reactive rather than predictive inventory management, causing
both wastage (~10–15% expiry) and shortages; (c) stale, unsegmented donor databases
with sub-2% campaign response; (d) emergency fulfillment that depends on personal
networks, with no SLA, fairness, or audit trail; and (e) a complete absence of
analytics for decision-makers.

## 3. Objectives

1. **Connect** donors, blood banks, hospitals, patients, and emergency operators on one platform with strict role-based access control.
2. **See** real-time, unit-level inventory across all participating blood banks.
3. **Predict** demand and shortages per blood group and region using time-series ML.
4. **Respond** to emergencies with AI-ranked, explainable donor matching, cutting request-to-match time from hours to minutes.
5. **Recruit** through AI-generated, targeted donor campaigns instead of blanket messaging.
6. **Decide** with an eight-dashboard analytics centre and natural-language AI insights.

## 4. Scope

A responsive web SaaS platform covering: a public website with an eligibility checker
and emergency-request intake; six role-based portals (Super Admin, Blood Bank Admin,
Hospital Admin, Donor, Patient, Emergency Operator); six AI modules (donor matching,
demand forecasting, shortage prediction, donor-response prediction, campaign
generation, RAG chatbot); a real-time layer (WebSocket); and an analytics centre.
Native mobile apps, payment processing, and live GPS tracking are out of scope for
v1 but the API-first design keeps them possible without backend redesign.

## 5. Proposed System & Methodology

The system is built as a **modular monolith backend** (Java 21 / Spring Boot 3) with a
**separate Python AI microservice** (FastAPI) and a **React/TypeScript single-page
application**, over **PostgreSQL 16** (with pgvector for the chatbot). A guiding
architectural principle is that **AI is advisory and non-blocking** — core blood
workflows function with the AI service unavailable, enforced by a circuit breaker
with rule-based fallback.

Development followed a **ten-phase professional process**: requirements → architecture
& database design → UI/UX → backend → frontend → AI modules → analytics → testing →
deployment → documentation.

## 6. Technology Stack

| Layer | Technology |
|---|---|
| Frontend | React 18, TypeScript, Vite, TailwindCSS, ShadCN UI, React Query, Recharts |
| Backend | Java 21, Spring Boot 3, Spring Security, JWT, Spring Data JPA, Flyway |
| AI Service | Python 3.12, FastAPI, scikit-learn, XGBoost, Prophet, pandas, NumPy |
| Database | PostgreSQL 16 + pgvector |
| Realtime | WebSocket (STOMP) |
| DevOps | Docker, Docker Compose, GitHub Actions |

## 7. Key Features & Innovations

- **Explainable emergency donor matching** — every donor's rank shows a per-factor breakdown (distance, recency, response rate, AI-predicted response probability).
- **Optimistic-locked unit reservation** — proven by a concurrency test to make double-reservation impossible, with a database partial-unique index as defense in depth.
- **Prophet-vs-XGBoost demand forecasting** with data-driven champion selection by backtest accuracy.
- **Shortage forecasting as a depletion simulation** against forecast demand and expiry, not a static threshold.
- **Privacy by data shape** — donor contact details are structurally absent from requester/operator DTOs; the platform mediates all contact.
- **A safety-guardrailed RAG chatbot** that refuses medical/diagnostic questions and answers only from a curated knowledge base.

## 8. Expected Outcomes

A startup-grade, deployable healthcare platform meeting measurable targets:
emergency match time < 15 minutes, fulfillment rate ≥ 90%, blood wastage < 5%, weekly
demand-forecast MAPE ≤ 15%, and donor-response prediction AUC ≥ 0.75 (achieved: 0.767).

## 9. Verification Summary

Frontend (TypeScript strict build + 15 unit/component tests) and the AI service (18
tests including the AUC and chatbot-guardrail thresholds) were executed green during
development. The backend ships 35 tests — including a Testcontainers concurrency proof
and a full RBAC matrix suite — gated by an 80% JaCoCo coverage threshold, run in CI.

## 10. Conclusion

BloodLink AI demonstrates that a single, well-architected platform can replace the
fragmented, manual blood-logistics process with a connected, predictive, and
auditable system — one that is genuinely safer because its intelligence augments,
rather than gatekeeps, the workflows that save lives.
