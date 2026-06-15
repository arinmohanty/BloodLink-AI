# BloodLink AI — Frontend Component Hierarchy & Navigation (Phase 3)

React 18 + TypeScript + Vite · TailwindCSS + ShadCN UI · React Router 6 · React Query 5 · Recharts. This document fixes the folder structure, component tree, routing/navigation per role, data-layer patterns, and the responsive strategy that Phase 5 implements.

---

## 1. Frontend Folder Structure (feature-sliced)

```
frontend/src/
├── app/                        # application shell & wiring
│   ├── App.tsx                 # providers: Theme, QueryClient, Router, Toaster
│   ├── router.tsx              # route tree + role guards (see §3)
│   ├── providers/
│   │   ├── ThemeProvider.tsx
│   │   ├── AuthProvider.tsx    # session state, token refresh orchestration
│   │   └── WebSocketProvider.tsx # STOMP client, subscription registry, fallback
│   └── layouts/
│       ├── PublicShell.tsx     # navbar + footer (public pages)
│       ├── AppShell.tsx        # sidebar + topbar + <Outlet/> (portals)
│       └── AuthLayout.tsx      # split brand panel (login/register)
│
├── components/
│   ├── ui/                     # ShadCN primitives (generated, never hand-edited)
│   │   └── button.tsx card.tsx dialog.tsx sheet.tsx table.tsx tabs.tsx
│   │       badge.tsx input.tsx select.tsx form.tsx command.tsx toast.tsx ...
│   └── shared/                 # BloodLink composites (the real design system)
│       ├── StatusBadge.tsx     # canonical status→color mapping (design-system §2.2)
│       ├── BloodGroupChip.tsx  # group + palette color + optional count
│       ├── KpiCard.tsx         # value, delta, trend sparkline, loading skeleton
│       ├── DataTable.tsx       # TanStack-table wrapper: server pagination/sort/
│       │                       #   filter, column visibility, mobile card mode
│       ├── ChartCard.tsx       # title, updated-at, export menu, <figcaption>
│       ├── PageHeader.tsx      # title, breadcrumbs, action slot
│       ├── EmptyState.tsx / ErrorState.tsx / Skeletons.tsx
│       ├── ConfirmDialog.tsx   # destructive-action pattern (typed confirm)
│       ├── DateRangePicker.tsx
│       ├── LiveIndicator.tsx   # ● live / ○ reconnecting
│       ├── NotificationBell.tsx + NotificationList.tsx
│       ├── CommandPalette.tsx  # ⌘K: navigation + entity search
│       └── ChatbotWidget.tsx   # floating bubble + conversation sheet
│
├── features/                   # one slice per domain; pages compose features
│   ├── auth/        {components: LoginForm, RegisterWizard, ResetForms;
│   │                 api.ts; hooks: useLogin, useRegister; types.ts}
│   ├── donor/       {EligibilityHero, DonationTimeline, CampList,
│   │                 AlertCard, ProfileMedicalForm; api.ts; hooks}
│   ├── inventory/   {StockByGroupGrid, UnitTable, FefoPanel, TestingForm,
│   │                 CollectionForm, ThresholdEditor; api.ts; hooks}
│   ├── requests/    {RequestForm, RequestTable, RequestTimeline,
│   │                 ApproveDialog (FEFO pre-check + conflict recovery),
│   │                 AvailabilityHeatGrid, CompatibilityPanel}
│   ├── emergency/   {IntakeSheet, EmergencyBoard (kanban), RankedDonorTable
│   │                 (+ ScoreBreakdown), WaveControls, EscalateDialog}
│   ├── campaigns/   {CampaignTable, CampaignWizard (Audience/Content/Review),
│   │                 AudiencePreview, AiDraftPanel, FunnelChart}
│   ├── analytics/   {ExecutiveTab, InventoryTab, DemandSupplyTab,
│   │                 GeographicTab, EmergencyTab, CampaignTab, BehaviorTab,
│   │                 InsightFeed, ExportMenu; charts/ per-tab Recharts comps}
│   ├── ai/          {ForecastChart, ShortageBoard, ModelHealthTable,
│   │                 AccuracyComparison}
│   ├── admin/       {UserTable, TenantOnboardingWizard, AuditLogTable
│   │                 (+ JsonDiffViewer), SecurityEventTable, ReportCards}
│   ├── notifications/ {center page comps, PreferencesGrid}
│   └── chat/        {ConversationView, MessageBubble, SourceCitations}
│
├── pages/                      # thin route components: compose features only
│   ├── public/      Landing About Services HowItWorks Compatibility
│   │                EligibilityChecker Faq Blog BlogPost Contact
│   │                EmergencyRequest TrackRequest
│   ├── auth/        Login Register ForgotPassword ResetPassword VerifyEmail
│   ├── donor/       Dashboard History Camps Alerts
│   ├── hospital/    Dashboard Requests RequestDetail Availability
│   ├── bank/        Dashboard Inventory Collections Testing Requests
│   │                Camps Campaigns CampaignDetail Donors
│   ├── emergency/   Center
│   ├── admin/       Dashboard Users Tenants AiMonitoring Audit Reports
│   ├── shared/      Analytics AiInsights Profile Settings Notifications
│   └── NotFound / Forbidden
│
├── lib/
│   ├── apiClient.ts            # fetch wrapper: auth header, X-Request-Id,
│   │                           #   problem+json parsing, 401→refresh-once queue
│   ├── queryKeys.ts            # typed React Query key factory (single source)
│   ├── ws.ts                   # STOMP helpers, topic builders
│   ├── format.ts               # dates, units, distances, relative time
│   ├── compatibility.ts        # blood compatibility matrix (mirrors backend)
│   └── chartTheme.ts           # reads CSS vars → Recharts theme (re-theme on toggle)
│
├── types/                      # generated from OpenAPI (openapi-typescript)
│   └── api.d.ts                # DTOs stay in lockstep with backend contract
├── styles/tokens.css           # design-system §2 variables (only place with colors)
└── main.tsx
```

**Rules**: `pages/` never calls `apiClient` directly (features own data); `features/` never import each other except through `shared/`; `components/ui/` is ShadCN-generated and treated as vendored.

## 2. Component Tree (authenticated shell)

```mermaid
flowchart TD
    App --> ThemeProvider --> QueryClientProvider --> AuthProvider --> WebSocketProvider --> RouterProvider
    RouterProvider --> PublicShell & AuthLayout & AppShell
    AppShell --> Sidebar[Sidebar - role-filtered nav]
    AppShell --> Topbar
    Topbar --> CommandPalette & NotificationBell & ThemeToggle & UserMenu
    AppShell --> Outlet[Outlet - page]
    AppShell --> ChatbotWidget
    Outlet --> PageHeader & PageContent
    PageContent --> KpiCard & DataTable & ChartCard & FeatureComponents[feature components]
```

## 3. Routing & Navigation Maps per Role

Route guards: `<RequireAuth roles={[...]}>` wraps portal subtrees; unauthorized → `/forbidden` (authenticated) or `/login?next=` (anonymous). After login, redirect by role.

| Role | Home route | Sidebar items |
|---|---|---|
| DONOR | `/donor` | Dashboard · Donation History · Camps · Alerts · Notifications · Profile · Settings (+ chatbot) |
| HOSPITAL_ADMIN | `/hospital` | Dashboard · Requests · Availability · Analytics · Notifications · Profile · Settings |
| BLOOD_BANK_ADMIN | `/bank` | Dashboard · Inventory · Collections · Testing · Requests · Donors · Camps · Campaigns · Analytics · AI Insights · Notifications · Settings |
| EMERGENCY_OPERATOR | `/emergency` | Emergency Center · Availability · Emergency Analytics · Notifications · Settings |
| SUPER_ADMIN | `/admin` | Dashboard · Users · Blood Banks · Hospitals · Analytics · AI Insights · AI Monitoring · Audit Logs · Reports · Settings |
| PATIENT | `/me/requests` | My Requests · New Request · Notifications · Settings (+ chatbot) |

Shared routes (`/analytics`, `/ai-insights`, `/profile`, `/settings`, `/notifications`) render role-scoped data — tabs and filters are permission-filtered by the same `can(permission)` helper the sidebar uses, generated from the PRD §5 matrix and kept in `lib/permissions.ts`.

```mermaid
flowchart LR
    L[/login/] -->|DONOR| D[/donor/]
    L -->|HOSPITAL_ADMIN| H[/hospital/]
    L -->|BLOOD_BANK_ADMIN| B[/bank/]
    L -->|EMERGENCY_OPERATOR| E[/emergency/]
    L -->|SUPER_ADMIN| A[/admin/]
    L -->|PATIENT| P[/me/requests/]
```

## 4. Data Layer Patterns (React Query + WebSocket)

1. **Query keys** from one factory: `qk.requests.list(filters)`, `qk.inventory.summary(bankId)` … — typo-proof invalidation.
2. **Server state only in React Query**; UI state in component state; session in `AuthProvider`. No Redux.
3. **WebSocket → cache**: subscriptions don't render data directly; handlers `queryClient.setQueryData`/`invalidateQueries` so REST and WS share one source of truth. Row-flash animation keys off `dataUpdatedAt`.
4. **Fallback**: `WebSocketProvider` exposes `connected`; while disconnected, live-tagged queries switch to `refetchInterval: 15s` automatically; `<LiveIndicator>` reflects mode.
5. **Mutations**: optimistic only for low-risk toggles (mark-read); inventory/request mutations are pessimistic — server confirms, then invalidate. 409 conflict from approve-dialog triggers FEFO re-suggestion flow, not a toast-and-lose-work.
6. **Auth**: `apiClient` queues parallel 401s behind one refresh call; refresh failure → hard logout + redirect.
7. **Types**: `api.d.ts` generated from the backend OpenAPI spec in CI — frontend cannot drift from the Phase 2 contract silently.

## 5. Responsive Breakpoint Strategy

| Breakpoint | Width | Shell | Tables | Charts | Kanban |
|---|---|---|---|---|---|
| `base` | <640 | bottom tab bar (4 + More sheet); topbar condensed | card list (top 3 fields + expand) | full-width, stacked, simplified axes | swipeable single column |
| `md` | ≥768 | collapsible icon sidebar | horizontal-scroll table with pinned first column | 2-col grid | 2 columns |
| `lg` | ≥1024 | full sidebar (collapsible) | full table | dashboard grid 2–3 col | full board |
| `xl/2xl` | ≥1280/1536 | + wider content max-w | + more default columns | 3–4 col grid | + detail panel docked |

Touch targets ≥ 44 px from `md` down; dialogs become full-screen `Sheet`s below `md`; hover-only affordances (row actions) get visible kebab menus on touch.

## 6. Accessibility Implementation Notes

- Radix primitives (via ShadCN) supply focus trap, `aria-*`, keyboard nav — composites must not break them (lint: no `div onClick` without role/key handler).
- One global `aria-live="polite"` region in `AppShell` for toasts + debounced WS announcements ("3 requests updated").
- `DataTable` renders semantic `<table>`, `aria-sort` on sortable headers, captioned; card-mode keeps reading order.
- `ChartCard` requires a `summary` prop → rendered `<figcaption>` (visually hidden) so dashboards are screen-reader meaningful.
- Full checklist: [design-system.md §9](design-system.md) — verified per page in Phase 8.

## 7. Shared Component Inventory → ShadCN Mapping

| Composite | Built on (ShadCN/Radix) | Used by |
|---|---|---|
| StatusBadge / BloodGroupChip | `badge` | every portal |
| KpiCard | `card` + Recharts sparkline | all dashboards |
| DataTable | `table` + TanStack Table | 14 screens |
| ChartCard | `card` + `dropdown-menu` + Recharts | analytics, AI, dashboards |
| ConfirmDialog | `alert-dialog` + `input` | discard, cancel, deactivate |
| CommandPalette | `command` (cmdk) | AppShell |
| NotificationBell/List | `popover`, `scroll-area` | AppShell |
| IntakeSheet / mobile dialogs | `sheet` | emergency, mobile |
| CampaignWizard / RegisterWizard | `tabs` + `form` (RHF + zod) | campaigns, auth |
| DateRangePicker | `popover` + `calendar` | analytics, audit, reports |
| JsonDiffViewer | custom | audit logs |
| ChatbotWidget | `sheet` + `scroll-area` | donor/patient/public |

All forms: **react-hook-form + zod** resolvers; zod schemas mirror backend Bean Validation rules (lengths, regex, ranges) so users get instant feedback that matches server behavior.

---

*Phase 3 complete. Next: Phase 4 — Backend development (Spring Boot scaffold, Flyway `V1__init.sql`, auth, core domain modules, Docker Compose).*
