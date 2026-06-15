# Phase 8 — Testing & Hardening

Roadmap weeks 13–14.

- **[Testing Report](testing-report.md)** — suite inventory, coverage strategy, the tests that prove non-CRUD correctness, defects found & fixed.
- **[Security Review](security-review.md)** — OWASP Top 10 (2021) + healthcare-privacy assessment against implemented controls.

## Snapshot

- **33/33 tests verified green on this machine** (AI service 18, frontend 15).
- **35 backend tests written** (pure-logic unit + Testcontainers concurrency + MockMvc RBAC) — run under Maven + Docker (the one environment gap here), gate before Phase 9.
- **JaCoCo 80% line-coverage gate** wired into the Maven `verify` phase — build fails below threshold.
- **5 real defects** surfaced and fixed by the suites during this phase (TS-strict unused imports, a 500 KB bundle regression, AI-4 AUC below target, a chatbot guardrail gap). Encoding ML quality as test thresholds is what caught the AUC and guardrail issues.

## Headline tests

| Test | Proves |
|---|---|
| `ReservationConcurrencyTest` | two banks can never double-reserve a unit (optimistic lock + DB partial-unique index, real PostgreSQL) |
| `RbacMatrixTest` | PRD §5 authorization enforced at the HTTP boundary (401/403/200) |
| `BloodUnit*` / `BloodRequest*` state machine tests | illegal lifecycle moves rejected before persistence |
| `test_ai4_classifier_beats_auc_target` | response model held to AUC ≥ 0.75 |
| `test_ai6` guardrail | chatbot refuses medical questions, answers only from the KB |
