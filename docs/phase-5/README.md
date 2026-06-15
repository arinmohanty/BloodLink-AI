# Phase 5 — Frontend Development

Phase 5 spans roadmap weeks 6–9, delivered in parts.

| Part | Scope | Status |
|---|---|---|
| **Part 1 — Foundation, Public Site & Auth** | Vite/React/TS scaffold, design tokens, core lib (typed API client, query keys, WS), the three providers, shells + role-guarded router, ShadCN-style primitives + shared components, full public website + auth flows | ✅ |
| **Part 2 — Portals** | donor, hospital, blood bank, emergency portals; feature API hooks; DataTable/ChartCard/PageHeader; dialogs; notification center, profile, settings | ✅ |

**Verified on this machine**: `npm run build` passes TypeScript strict mode (1749 modules, 135 KB gzipped); `npm test` green (4/4). This is real, compiling code — not pseudocode.

## Part 2 — Portal screens (delivered)

```
components/ui/        + table, tabs, dialog, select
components/shared/    + DataTable (server-paginated), ChartCard (figcaption a11y), PageHeader
features/             donor/ inventory/ requests/ emergency/ notifications/  (React Query hooks)
pages/
  donor/      Dashboard (eligibility hero, alerts, KPIs) · Alerts · Camps · History
  hospital/   Dashboard · Requests (+ create dialog, live sync) · RequestDetail (timeline) · Availability
  bank/       Dashboard (stock grid) · Inventory (FEFO filters) · Collections · Testing
              (screen dialog) · RequestInbox (approve + distribute dialogs)
  emergency/  Center (live board + AI match panel with score breakdowns + alert waves)
  shared/     Notifications · Profile (+ DonorProfileForm) · Settings (theme)
```

### Part 2 design decisions (viva notes)

1. **The approve dialog recovers from a 409 instead of losing work** (`bank/RequestInbox.tsx`): selecting FEFO units and hitting `UNIT_CONFLICT` (another admin grabbed one) refetches the list, shows an inline notice, and keeps the dialog open — the exact wireframe requirement, exercising the backend's optimistic lock end-to-end.
2. **Emergency match panel renders the score breakdown the backend computes**: each ranked donor shows distance / recency / response-rate / AI-probability factors, and a `degraded` banner appears when ranking is rule-based — the "explainable, AI-optional" guarantee made visible.
3. **Live updates flow through one hook** (`useRequestSync`): subscribes to the tenant request topic, invalidates the requests query, and surfaces `connected` for `<LiveIndicator>`; the same pattern drives the emergency board.
4. **DTO-encoded privacy reaches the UI**: the match panel literally has no donor phone field to render because `MatchedDonor` doesn't carry one.
5. **Testing screens submit all required screens together** and the dialog turns destructive (discard) the instant any screen is marked FAIL — matching the backend's all-pass-or-discard rule.

### Still placeholder (later phases, by design)
- Bank camps & **campaigns** (campaigns are Phase 6, AI-driven) · **Analytics** and **AI Insights** centers (Phase 7) · super-admin screens (user/tenant management, audit viewer — Phase 7 alongside their data). Routes resolve to a labelled `<Placeholder>`.

---

## 1. Folder Structure (implemented)

```
frontend/
├── package.json · vite.config.ts · tsconfig.json · tailwind.config.js · postcss.config.js
├── index.html · Dockerfile · nginx.conf
└── src/
    ├── main.tsx
    ├── styles/tokens.css           # the ONLY place colors live (light + dark)
    ├── app/
    │   ├── App.tsx                 # provider stack: Theme→Query→Auth→WebSocket→Router
    │   ├── router.tsx              # full route tree, role-guarded portal subtrees
    │   ├── RequireAuth.tsx         # guard: anon→/login?next, wrong role→/forbidden
    │   ├── providers/              # ThemeProvider, AuthProvider, WebSocketProvider
    │   └── layouts/                # PublicShell, AuthLayout, AppShell (per-role sidebar)
    ├── lib/
    │   ├── apiClient.ts            # fetch wrapper: bearer, X-Request-Id, problem+json,
    │   │                           #   401→refresh-once with parallel-request queue
    │   ├── queryKeys.ts            # typed React Query key factory
    │   ├── ws.ts                   # STOMP client + topic builders
    │   ├── permissions.ts          # PRD §5 matrix projection (nav + guards)
    │   ├── compatibility.ts        # blood matrix mirror of backend (+ test)
    │   ├── format.ts · chartTheme.ts · utils.ts
    ├── components/
    │   ├── ui/                     # button, card, input, label, badge (ShadCN-style)
    │   └── shared/                 # StatusBadge, BloodGroupChip, KpiCard, states,
    │                               #   LiveIndicator, ThemeToggle, NotificationBell
    ├── pages/
    │   ├── public/                 # Landing, Compatibility, EligibilityChecker,
    │   │                           #   EmergencyRequest, TrackRequest, content (About…FAQ)
    │   ├── auth/                   # Login, Register (3-step), PasswordReset, VerifyEmail
    │   ├── Placeholder.tsx · system.tsx (404/403)
    └── types/api.ts                # hand-mirrored DTOs (CI generates from OpenAPI)
```

## 2. Design Decisions Worth Defending (viva notes)

1. **Access token in memory, refresh token in an HttpOnly cookie**: the SPA holds the short-lived access token only in a module variable (XSS can't read it from `localStorage`), while the browser ships the rotating refresh cookie to `/auth/refresh`. On boot the app attempts a silent refresh to restore the session.
2. **401 → refresh-once with a shared promise**: a burst of parallel requests that all see a 401 wait on a single in-flight refresh, then replay — no refresh stampede, no duplicate token rotation (which would trip the backend's reuse detection).
3. **WebSocket writes into the React Query cache, never the UI directly**: handlers invalidate/`setQueryData` so REST and realtime share one source of truth; when the socket is down, `connected=false` flips live queries to 30s polling and `<LiveIndicator>` shows the mode. Graceful degradation is visible, not silent.
4. **Tokens are the only place colors live**: `tokens.css` defines HSL variables for both themes; every component uses Tailwind utilities mapped to them, so dark mode is a class toggle and charts re-theme live by reading the CSS variables at render.
5. **The compatibility matrix is duplicated *with a test that enforces agreement*** with the backend — the frontend test asserts the same universal-donor/recipient/Rh invariants as the Java `BloodGroupTest`, so drift fails CI on both sides.
6. **Permissions projection drives navigation, backend enforces it**: `permissions.ts` mirrors the PRD §5 matrix to decide which sidebar items and routes to show; this is UX only — the server remains the authorization boundary.
7. **DTO shape carries privacy guarantees into the client too**: `MatchedDonor` in `types/api.ts` has no contact fields, mirroring the backend DTO — the UI literally cannot render a donor's phone number.

## 3. How to Run

```bash
cd bloodlink-ai/frontend
npm install
npm run dev          # http://localhost:5173, proxies /api and /ws to :8080
# build + verify:
npm run build        # tsc -b (strict) + vite build
npm test             # vitest
```

With the backend running (Phase 4) and dev seed data, the full public site and auth flow work end-to-end: register → MailHog verification link → login → role-based redirect into the (placeholder) portal shell.

## 4. What's Real vs Placeholder

- **Real & complete**: design system, all providers, API client, WS plumbing, routing + guards, all shared components, the entire public website (landing with live stats, interactive compatibility guide, eligibility checker hitting the real engine, public emergency intake + tracking, content pages), and all auth pages (login, 3-step register, forgot/reset, verify-email).
- **Placeholder (Part 2)**: the portal page *bodies* (donor/hospital/bank/emergency/admin dashboards, inventory, requests, analytics). Their shell, navigation, guards, and data layer are wired; only the page content is pending. Routes resolve to a `<Placeholder>` that names the screen.

## 5. Production Considerations

- Multi-stage Dockerfile builds the SPA and serves it from `nginx:alpine`, which also reverse-proxies `/api` + `/ws` and applies coarse rate limits and security headers (`nginx.conf` = the architecture §6 edge).
- Hashed asset filenames with immutable cache headers; SPA history-mode fallback to `index.html`.
- Bundle is a single 111 KB gzip chunk today; route-level `React.lazy` code-splitting is the obvious next optimization when portal pages land.

## 6. Next (Part 2)

Donor dashboard (eligibility hero, alerts, camps) → hospital requests + availability → blood bank inventory/collection/testing/approve-distribute → emergency console (board + ranked donors + waves) → admin → shared DataTable, ChartCard, notification center.
