# Literature Survey

A review of existing systems, techniques, and research relevant to BloodLink AI,
establishing the gap the project addresses.

---

## 1. Existing Blood-Management Systems

| System / Category | Strengths | Limitations BloodLink addresses |
|---|---|---|
| **eRaktKosh (India, NIC)** | National blood-bank registry; standardized stock reporting | Primarily an inventory registry; limited predictive analytics, no AI donor matching, weak donor engagement loop |
| **Blood-bank ERP / hospital LIS modules** | Robust collection/testing records within one institution | Single-institution silos; no cross-bank real-time visibility or demand forecasting |
| **Donor-recruitment apps (e.g., social blood-finder apps)** | Mobilize donors via location + group | Expose donor contact directly (privacy risk); no eligibility enforcement, inventory, or fulfillment workflow; matching is naive (broadcast) |
| **Red Cross / national donor portals** | Camp scheduling, appointment booking | Recruitment-focused; not an end-to-end supply-chain or analytics platform |

**Gap:** no widely available system unifies *real-time cross-bank inventory*,
*predictive analytics*, *privacy-preserving AI donor matching*, and *full fulfillment
workflow* in one platform. BloodLink AI targets exactly this intersection.

## 2. Demand Forecasting for Perishable Healthcare Supplies

- **Time-series forecasting** is the standard approach for blood demand. The literature
  favours decomposable models capturing **trend + multiple seasonalities** (weekly
  surgical/trauma cycles, yearly accident/festival swells).
- **Prophet** (Taylor & Letham, 2018) provides an additive trend/seasonality/holiday
  model that is robust to missing data and interpretable — well suited to weekly blood
  demand with a yearly component.
- **Gradient-boosted trees (XGBoost)** (Chen & Guestrin, 2016) model demand as a
  regression over engineered calendar and lag features, often competitive with or
  better than classical methods on structured series.

**Design choice:** BloodLink runs **both** models and selects a champion by backtest
MAPE — neither is universally best, so the system lets the data decide and surfaces the
comparison (a recommended practice in applied forecasting).

## 3. Shortage / Inventory Risk Prediction

- Perishable-inventory research (newsvendor and depletion-simulation models) shows that
  *threshold alerts on current stock are insufficient* — they ignore the interaction of
  incoming demand and expiry.
- BloodLink models shortage as a **forward depletion simulation**: stock is decremented
  by forecast demand and scheduled expiries day-by-day until it crosses a safety floor,
  yielding a *days-until-shortage* estimate and a risk band. This captures the FEFO
  reality that "adequate" stock can still expire before use.

## 4. Donor Response Prediction

- Predicting whether a contacted donor will actually respond is a **binary
  classification** problem over behavioural features (recency, frequency, distance,
  engagement) — conceptually an RFM-style model common in engagement/churn literature.
- Gradient-boosted classifiers (XGBoost) are a strong, interpretable baseline; AUC is
  the appropriate metric for ranking-oriented use (who to contact first). BloodLink's
  model achieves 0.767 AUC on held-out data and feeds the probability directly into the
  matching score.

## 5. Recommendation / Ranking for Emergency Matching

- Emergency donor matching is a **constrained ranking** problem: a hard compatibility
  and eligibility filter followed by a weighted score. The literature on explainable
  ranking stresses **transparency in high-stakes domains** — operators must see *why* a
  candidate ranks where it does.
- BloodLink uses a transparent weighted model (not a black box) with a per-factor
  breakdown, and Laplace smoothing to avoid over-trusting tiny response samples — a
  standard small-sample correction.

## 6. Retrieval-Augmented Generation (RAG) for Domain Chatbots

- **RAG** (Lewis et al., 2020) grounds a language model's answers in retrieved documents,
  reducing hallucination — critical for a health-adjacent assistant.
- Vector similarity over embeddings (with stores such as **pgvector**) is the standard
  retrieval substrate. For an offline-capable academic deployment, **TF-IDF retrieval**
  (Spärck Jones; Salton) is a proven, dependency-light alternative.
- **Safety guardrails** that refuse out-of-scope/medical queries *before* retrieval are
  an established responsible-AI pattern; BloodLink's chatbot refuses diagnostic
  questions and answers only from a curated knowledge base, with citations.

## 7. Architecture & Security Foundations

- **Modular monolith vs microservices:** recent architecture literature (e.g., the
  "modular monolith" movement) argues for clear module boundaries within a single
  deployable until scale justifies distribution — adopted here, with the AI service split
  out for language/runtime reasons.
- **Transactional Outbox pattern** (microservices patterns literature) for reliable,
  atomic notification dispatch — adopted for BloodLink's notifications.
- **OWASP Top 10 (2021)** and JWT best practices (rotation with reuse detection) inform
  the security design.

## 8. Summary of the Gap & Contribution

Prior systems address *pieces* — registries, single-institution ERPs, or
contact-broadcasting donor apps. The forecasting, response-prediction, and RAG
techniques are individually well-established. **BloodLink AI's contribution is the
integration**: a single, privacy-preserving, end-to-end platform that combines
real-time cross-bank inventory, dual-model demand forecasting, simulation-based shortage
prediction, explainable AI matching, and a safety-guardrailed assistant — with the
disciplined engineering (modular architecture, concurrency-safe reservation, 80%
coverage gate, OWASP review) of a production system rather than a prototype.

## References (indicative)

1. Taylor, S. J., & Letham, B. (2018). *Forecasting at Scale* (Prophet). The American Statistician.
2. Chen, T., & Guestrin, C. (2016). *XGBoost: A Scalable Tree Boosting System.* KDD.
3. Lewis, P., et al. (2020). *Retrieval-Augmented Generation for Knowledge-Intensive NLP Tasks.* NeurIPS.
4. Salton, G., & McGill, M. (1983). *Introduction to Modern Information Retrieval* (TF-IDF).
5. OWASP Foundation. *OWASP Top 10 (2021).*
6. Richardson, C. (2018). *Microservices Patterns* (Transactional Outbox).
7. Ministry of Health & Family Welfare, India. *eRaktKosh — National Blood Cell.*
