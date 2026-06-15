# Phase 7 — Analytics & Tracking Center

Roadmap weeks 11–12. Delivered the analytics dashboards (frontend, **verified building** on this machine) and the backend aggregate-query module + AI-insights endpoints that feed them.

**Verified on this machine**: `npm run build` passes TypeScript strict and now **code-splits** the chart-heavy pages — Recharts is fetched only when a user opens Analytics/AI-Insights, so the main bundle is back to **136 KB gzipped** (down from 257 KB before splitting). Backend analytics is written against the same contract but, like the rest of the backend, was not compiled here (no Maven).

---

## 1. What was built

### Frontend (`features/analytics/`, `pages/shared/`)
```
features/analytics/types.ts   response shapes (mirror of the backend DTOs)
features/analytics/api.ts      React Query hooks (executive, inventory, demand-supply,
                               emergency, donor-behavior, ai-insights, forecast)
components/shared/charts.tsx   Recharts wrappers that re-read CSS vars on theme flip:
                               LineSeries · BarSeries · DonutChart · ForecastChart
pages/shared/Analytics.tsx     5-tab center: Executive · Inventory · Demand vs Supply ·
                               Emergency · Donor Behavior
pages/shared/AiInsights.tsx    NL insight feed · demand forecast (champion + MAPE +
                               confidence band) · shortage board
```
Both pages are **lazy-loaded** (`React.lazy` + `Suspense`) so the chart library lands in its own chunk.

### Backend (`analytics/`, `ai/`)
```
analytics/dto/AnalyticsDtos.java   all dashboard DTOs
analytics/AnalyticsRepository.java native PostgreSQL aggregates (group stock, status
                                   breakdown, weekly flow, emergency funnel + trend,
                                   avg fulfillment hours, demand-vs-supply, frequency
                                   buckets, lapsing donors)
analytics/AnalyticsService.java    composes DTOs + derives recommendations/insights text
analytics/AnalyticsController.java GET /analytics/{executive,inventory,demand-supply,
                                   emergency,donor-behavior} (role-scoped)
ai/AiInsightsService.java          current stock → AI-3 shortage → NL insight feed
ai/AiController.java               + GET /ai/insights, GET /ai/forecasts
ai/AiClient.java                   + getForecast / evaluateShortage (circuit-breakered)
```

## 2. The eight dashboards (PRD mapping)

| PRD dashboard | Where | Status |
|---|---|---|
| Executive | Analytics → Executive (KPIs + AI recommendations) | ✅ |
| Blood Inventory | Analytics → Inventory (stock bar, status donut, weekly-flow bar) | ✅ |
| Demand vs Supply | Analytics → Demand vs Supply (overlaid lines + textual insight) | ✅ |
| Emergency Response | Analytics → Emergency (match/success/fulfillment KPIs, funnel, trend) | ✅ |
| Donor Behavior | Analytics → Donor Behavior (active/inactive, retention, frequency, lapsing list) | ✅ |
| AI Insights | AI Insights center (forecast + shortage board + NL feed) | ✅ |
| Campaign Analytics | — | ⬜ deferred (needs Phase 6 campaign send pipeline data) |
| Geographic | — | ⬜ deferred (district choropleth; GIS hook noted in architecture) |

Six of eight built. The two deferred ones depend on data that doesn't exist yet (campaign sends) or a GIS layer the architecture explicitly scoped out of v1 — documented honestly rather than faked.

## 3. Design Decisions Worth Defending (viva notes)

1. **Charts re-theme live without a remount.** Every Recharts wrapper reads the design-system CSS variables through a `useChartColors()` hook keyed on the resolved theme, so toggling dark/light recolors axes, grids and tooltips instantly — no hardcoded hex anywhere (the same token discipline as the rest of the UI).
2. **Code-splitting was a measured decision, not a guess.** The first build warned that the bundle crossed 500 KB once Recharts landed; I lazy-loaded exactly the two routes that import it and re-measured — main chunk 903 → 446 KB raw (136 KB gzipped), with `Analytics` (5.5 KB gz) and `AiInsights` (1.3 KB gz) as separate chunks. Users who never open analytics never download the chart library.
3. **Heavy aggregation lives in SQL, not Java.** Group stock, weekly flow, the emergency funnel and fulfillment-time percentiles are native PostgreSQL `filter (where …)` / `generate_series` queries — the database does the set work in one round trip instead of streaming rows into the app. These are the exact queries that become materialized views if measured load needs it (architecture §9).
4. **The AI insight feed degrades to empty, never errors.** `AiInsightsService` pulls live stock, asks AI-3 to evaluate shortage through the circuit-breakered client, and renders CRITICAL/HIGH assessments as natural-language insights ("AB− inventory is projected to become critical within 5 days"). If the AI service is down the feed is simply empty and the dashboards still render — advisory-only (AD-3), consistent with everywhere else.
5. **`figcaption` on every chart.** `ChartCard` requires a `summary` prop rendered as a visually-hidden `<figcaption>`, so each chart is meaningful to screen readers — dashboards aren't a wall of unlabelled `<svg>` to assistive tech (a11y §9).

## 4. How to See It

With the full stack up (`docker compose up`) and dev seed data, sign in as `bank@bloodlink.dev` or `admin@bloodlink.dev` → **Analytics** and **AI Insights** in the sidebar. The AI Insights forecast/shortage panels are populated by the live AI service; the analytics tabs by the backend aggregate queries over seeded inventory and requests.

## 5. Deferred (tracked)

| Item | Why | Lands in |
|---|---|---|
| Campaign analytics dashboard | needs campaign-send + tracking data (AI-5 pipeline) | when campaigns ship to prod |
| Geographic dashboard | needs a GIS map layer; architecture scoped it out of v1 but left the hook | post-v1 |
| Report & Export center (CSV/PDF) | Phase 9/admin surface | Phase 8/9 |
| Materialized views for dashboards | only if measured load needs it | ops/scale |
