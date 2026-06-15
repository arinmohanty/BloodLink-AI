# BloodLink AI — User Stories

Stories are grouped by epic, numbered `US-<epic>-<n>`, and written with acceptance criteria in Given/When/Then form. Priorities mirror [feature-breakdown.md](feature-breakdown.md).

**Definition of Done (applies to every story)**: code reviewed · unit + integration tests written · RBAC enforced and tested · audit log entry where state changes · OpenAPI documented · responsive UI · no OWASP Top-10 regressions.

---

## E1 — Authentication & RBAC

**US-1.1 (Must)** — As a *visitor*, I want to register as a donor or patient with my email so that I can access the platform.
- Given a valid registration form, when I submit, then an account is created in `UNVERIFIED` state and a verification email is sent within 30 s.
- Given a duplicate email, when I submit, then I receive a clear error without revealing whether the email exists to unauthenticated enumeration (generic message + email notice).
- Password must satisfy: ≥ 10 chars, upper, lower, digit; stored with BCrypt(12).

**US-1.2 (Must)** — As a *registered user*, I want to verify my email so that my account is activated.
- Given a verification link, when clicked within 24 h, then status becomes `ACTIVE`; expired links offer re-send.

**US-1.3 (Must)** — As a *user*, I want to log in and stay logged in safely.
- Given valid credentials, when I log in, then I receive an access token (15 min) and an HTTP-only refresh token (7 days).
- Given an expired access token, when the client calls refresh, then a new token pair is issued and the old refresh token is invalidated (rotation).
- Given a reused (already-rotated) refresh token, then the entire token family is revoked and a security event is logged.

**US-1.4 (Must)** — As a *user*, I want to reset a forgotten password.
- Reset token is single-use, expires in 1 h; all sessions are invalidated on successful reset.

**US-1.5 (Must)** — As the *platform*, I must enforce role-based access on every endpoint.
- Given any endpoint, when called by a role not granted in the permissions matrix (PRD §5), then the response is 403 and a security event is logged.
- An automated test suite asserts the full role×endpoint matrix.

**US-1.6 (Must)** — As the *platform*, I must rate-limit authentication endpoints.
- 5 failed logins → 15-minute account lockout + email notice; IP-level throttling on register/reset endpoints.

## E2 — Public Website

**US-2.1 (Must)** — As a *visitor*, I want a landing page that explains the platform and shows live statistics so that I trust and understand it.
- Hero, overview, features, AI capabilities, live stats (donors, units available, hospitals, requests fulfilled — from a cached public stats API), success stories, testimonials, CTA, footer.
- Lighthouse: performance ≥ 85, accessibility ≥ 95 on mobile.

**US-2.2 (Must)** — As a *prospective donor*, I want to check my eligibility without creating an account.
- Quiz (age, weight, recent donation, listed medical conditions, recent travel/illness) → verdict: ELIGIBLE / TEMPORARILY DEFERRED (with date) / CONSULT STAFF, with reasons.
- The verdict explicitly states it is guidance, not medical advice.

**US-2.3 (Must)** — As a *visitor*, I want an interactive blood compatibility guide.
- Selecting a recipient group highlights all compatible donor groups (and vice versa), for whole blood and components.

**US-2.4 (Must)** — As a *patient or family member*, I want to submit an emergency blood request without registering first.
- Form: patient name, blood group, units, hospital, city, contact, needed-by; CAPTCHA + per-IP rate limit.
- On submit, a request is created with origin `PUBLIC`, an operator is notified in < 5 s, and I get a tracking reference.

## E3 — Donor Portal

**US-3.1 (Must)** — As a *donor*, I want a dashboard that tells me at a glance whether I can donate today.
- Shows eligibility badge, next eligible date, total donations, estimated lives impacted (donations × 3), pending alerts, upcoming camps.

**US-3.2 (Must)** — As a *donor*, I want to manage my profile, location, and availability consent.
- Editable: contact, address (geocoded), availability windows, alert consent (on/off), preferred radius.
- Blood group is set once and only changeable via blood-bank verification.

**US-3.3 (Must)** — As a *donor*, I want to see my donation history.
- Timeline of donations with date, blood bank, camp, component; entries are created by blood banks and read-only to me; discrepancy report link.

**US-3.4 (Must)** — As a *donor*, I want to be reminded when I become eligible again.
- Given my last donation, when interval rules make me eligible, then I receive a notification that morning (configurable channel).

**US-3.5 (Must)** — As a *donor*, I want to find nearby donation camps.
- List sorted by distance from my location with date, time, organizer; one-tap interest registration.

**US-3.6 (Must)** — As a *donor*, I want to accept or decline emergency blood alerts in one tap.
- Alert shows: blood group needed, approximate area (not exact patient details), urgency, hospital zone.
- Accepting shares my response (not my phone number) with the operator; the platform mediates contact. Response timestamps feed AI-4.
- Declining is penalty-free and asks an optional reason.

**US-3.7 (Must)** — As a *donor*, I want a chatbot that answers donation questions.
- Answers grounded in the knowledge base with the source section shown; refuses diagnosis/medical-advice questions with a safe redirect.

## E4 — Blood Bank Portal

**US-4.1 (Must)** — As a *blood bank admin*, I want a dashboard of stock, expiring units, and pending requests.
- Stock by blood group with status colors against configurable min thresholds; units expiring in ≤ 7 days; request inbox count; shortage risk strip from AI-3.

**US-4.2 (Must)** — As a *blood bank admin*, I want to register walk-in donors and record collections.
- Collection record links donor, bag/unit number, component, volume, date, camp (optional); unit enters `COLLECTED` status; donor's last-donation date updates automatically.

**US-4.3 (Must)** — As a *blood bank admin*, I want a testing workflow before units become available.
- Unit moves `COLLECTED → TESTING → AVAILABLE` (all screens passed) or `→ DISCARDED` (with mandatory reason).
- Only `AVAILABLE` units appear in inventory and cross-bank availability.

**US-4.4 (Must)** — As a *blood bank admin*, I want unit-level inventory with expiry tracking.
- Filter by group/component/status/expiry window; FEFO ordering by default.
- A nightly job marks expired units `EXPIRED` and alerts; units within 7 days of expiry are flagged.

**US-4.5 (Must)** — As a *blood bank admin*, I want to approve hospital requests and reserve specific units.
- Approving a request reserves chosen units transactionally; two admins cannot reserve the same unit (optimistic locking proven by a concurrency test).
- Partial fulfillment supported with remaining-quantity tracking.

**US-4.6 (Must)** — As a *blood bank admin*, I want to record distribution to a hospital.
- Issue reserved units → `DISTRIBUTED` with handover details; the hospital's request timeline updates in real time.

**US-4.7 (Must)** — As a *blood bank admin*, I want to create and publish donation camps.
- Camp: name, venue, geo-location, date/time, capacity; publishing makes it visible to nearby donors.

**US-4.8 (Must)** — As a *blood bank admin*, I want AI-generated campaigns when shortage looms.
- From a shortage alert, "Generate campaign" produces editable SMS/email/push copy + a targeted audience (compatible, eligible, nearby, high response-probability donors); I review and schedule; sends and responses are tracked.

## E5 — Hospital Portal

**US-5.1 (Must)** — As a *hospital admin*, I want to create a blood request.
- Fields: group, component, units, priority (ROUTINE/URGENT/CRITICAL), needed-by, patient ref (internal), notes.
- On creation, nearby banks with matching stock are notified; I see suggested banks ranked by availability and distance.

**US-5.2 (Must)** — As a *hospital admin*, I want to see real-time availability across blood banks.
- Aggregate counts per group/component per bank (not unit serials); auto-updates via WebSocket; stale data (> 60 s) visibly flagged.

**US-5.3 (Must)** — As a *hospital admin*, I want to track every request through its lifecycle.
- Timeline shows every transition with timestamp and actor; SLA countdown for needed-by; live status without refresh.

**US-5.4 (Must)** — As a *hospital admin*, I want CRITICAL requests to trigger the emergency pipeline automatically.
- A CRITICAL request notifies operators, runs AI-1 matching, and appears on the emergency board within 5 s.

## E6 — Emergency Response Center

**US-6.1 (Must)** — As an *emergency operator*, I want to log a request from a phone call in under 60 seconds.
- Minimal intake form with smart defaults; keyboard-first; creates request with origin `OPERATOR`.

**US-6.2 (Must)** — As an *emergency operator*, I want AI-ranked donors for an emergency.
- Given an emergency request, when matching runs, then I get the top donors ranked by score with a visible per-factor breakdown (compatibility ✓, distance km, days since last donation, response rate, predicted response probability).
- Pool of 100k donors ranked in < 3 s; ineligible/non-consenting donors are excluded, never just down-ranked.

**US-6.3 (Must)** — As an *emergency operator*, I want to alert donors in staged waves.
- Wave 1 alerts top N; if accepted count < required within T minutes, wave 2 fires automatically; I can stop/extend waves manually; all responses appear live.

**US-6.4 (Must)** — As an *emergency operator*, I want compatibility expansion suggestions.
- When the exact group is insufficient, the system proposes the compatible-group order (e.g., A− needed → A−, O−) with available stock counts per alternative.

**US-6.5 (Must)** — As an *emergency operator*, I want a live board of all open emergencies.
- Kanban by status (NEW / MATCHING / DONORS_RESPONDING / FULFILLED / ESCALATED); WebSocket-driven; color-coded by time-to-needed-by.

## E7 — Super Admin

**US-7.1 (Must)** — As a *super admin*, I want to onboard and verify blood banks and hospitals.
- Onboarding wizard creates the tenant + first admin user; tenant stays `PENDING_VERIFICATION` (limited access) until I approve with license details.

**US-7.2 (Must)** — As a *super admin*, I want to manage users platform-wide.
- Search/filter by role, tenant, status; activate/deactivate; deactivation kills active sessions; every action audited.

**US-7.3 (Must)** — As a *super admin*, I want to monitor AI model health.
- Per model: version, last trained, prediction volume, rolling accuracy (forecast MAPE, classifier AUC), drift flag; manual retrain trigger.

**US-7.4 (Must)** — As a *super admin*, I want searchable audit and security logs.
- Filter by actor, action, entity, date range; export CSV; logs are append-only and tamper-evident (hash chain 🟨).

**US-7.5 (Must)** — As a *super admin*, I want a reports & export center.
- Generate CSV/PDF for: inventory summary, donations, requests & fulfillment, campaign performance, donor activity — with date-range and tenant filters.

## E8 — AI Modules

**US-8.1 (Must)** — As the *backend*, I want versioned AI endpoints with graceful degradation.
- Every AI call carries a correlation ID; timeouts/circuit breaker on the Spring side; when AI is down, core flows continue and AI features show "temporarily unavailable" with last-cached results where safe.

**US-8.2 (Must)** — As a *blood bank admin*, I want demand forecasts per blood group.
- Weekly/monthly/quarterly horizons; chart with history + forecast + confidence band; Prophet vs XGBoost accuracy comparison (MAPE/RMSE) visible on the AI monitoring page; champion model serves by default.

**US-8.3 (Must)** — As a *blood bank admin*, I want shortage forecasts with actionable alerts.
- Per group: projected days-until-shortage and risk level (LOW/MEDIUM/HIGH/CRITICAL); HIGH/CRITICAL generates an alert + recommended actions (campaign, inter-bank suggestion); alert ≥ 5 days before projected stockout when data allows.

**US-8.4 (Must)** — As an *operator*, I want donor response probabilities in match results.
- Each ranked donor shows predicted response probability with confidence; model is retrainable from accumulated real responses; AUC ≥ 0.75 on holdout reported in model card.

**US-8.5 (Must)** — As any *user*, I want a trustworthy chatbot.
- RAG over a curated KB (eligibility rules, donation process, compatibility, schedules, emergency guidance); answers cite the KB section; out-of-scope or diagnostic questions get a safe refusal + human contact path; conversation logs stored for KB improvement (PII-scrubbed).

**US-8.6 (Must)** — As the *team*, I want a synthetic data generator so models can be trained and demoed.
- Generates donors, donation histories, requests with weekly/seasonal patterns and regional variation; parameters and assumptions documented; deterministic seed for reproducible demos.

## E9 — Analytics

**US-9.1 (Must)** — As a *super admin*, I want an executive dashboard with AI recommendations.
- KPIs: total/active donors, units available, hospitals connected, emergency requests, critical groups; an AI-generated recommendation feed in plain language ("AB− projected critical within 5 days — launch campaign in Khurda district").

**US-9.2 (Must)** — As a *blood bank admin*, I want inventory analytics.
- Current stock (pie by group), expiring/reserved/distributed trends (bar/line), collection-vs-expiry heatmap by week; all filterable by date range; CSV/PDF export.

**US-9.3 (Must)** — As an *admin*, I want demand-vs-supply tracking.
- Overlaid lines per blood group, daily→yearly granularity; gap highlighting; auto-generated textual insight per period.

**US-9.4 (Must)** — As a *super admin*, I want geographic analytics.
- Donor density, hospital coverage, availability and demand by region (district level); architecture leaves a slot for a GIS map layer.

**US-9.5 (Must)** — As an *operator/admin*, I want emergency KPIs.
- Funnel: created → matched → donor accepted → fulfilled, with median times per stage; match rate, success rate, average fulfillment time, trends.

**US-9.6 (Must)** — As a *blood bank admin*, I want campaign analytics.
- Per campaign: sent, delivered, open rate (email), click rate, registrations, attributed donations; channel comparison.

**US-9.7 (Must)** — As a *blood bank admin*, I want donor behavior analytics.
- Active vs inactive (configurable inactivity threshold), donation frequency distribution, retention rate, lapsing-donor list for re-engagement.

## E10 — Realtime & Notifications

**US-10.1 (Must)** — As a *user*, I want a notification center.
- Bell with unread count; list with filters (alerts/requests/system); mark read/all-read; per-category channel preferences.

**US-10.2 (Must)** — As the *platform*, I must deliver notifications reliably.
- Outbox pattern: notification rows are committed with the triggering transaction and dispatched asynchronously; failed channel sends retry with backoff; delivery status visible to admins.

**US-10.3 (Must)** — As a *connected client*, I want live updates without refresh.
- WebSocket auth via JWT at handshake; clients subscribe only to authorized tenant topics (enforced server-side); on disconnect, React Query polling takes over transparently.

---

## Story Count & Traceability

| Epic | Stories | PRD link |
|---|---|---|
| E1 Auth & RBAC | 6 | FR-1, §5 |
| E2 Public Website | 4 | E2, FR-5 |
| E3 Donor Portal | 7 | FR-2 |
| E4 Blood Bank | 8 | FR-3, FR-7 |
| E5 Hospital | 4 | FR-4 |
| E6 Emergency | 5 | FR-5 |
| E7 Super Admin | 5 | FR-10 |
| E8 AI Modules | 6 | FR-6, §8 |
| E9 Analytics | 7 | FR-8 |
| E10 Realtime/Notifications | 3 | FR-9 |
| **Total** | **55** | |

These 55 stories cover all 96 Must-have features; finer-grained tasks are derived from them during each build phase.
