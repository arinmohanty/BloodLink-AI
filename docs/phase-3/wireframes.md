# BloodLink AI — Wireframes (Phase 3)

Low-fi wireframes for the 17 mandated pages, desktop-first (≥1024 px) with mobile notes. Shared chrome: authenticated pages use the **AppShell** (sidebar + topbar); public pages use the **PublicShell** (navbar + footer). Component names in `<angle brackets>` map to [component-hierarchy.md](component-hierarchy.md).

Legend: `▣` KPI/stat card · `▤` table · `◔` chart · `🔔` notification bell · `⌘` command palette trigger.

---

## 1. Landing Page (public)

```
┌────────────────────────────────────────────────────────────────┐
│ ◆ BloodLink AI   How it works  Compatibility  Blog  FAQ        │
│                              [Emergency Request] [Login][Sign up]│
├────────────────────────────────────────────────────────────────┤
│   Every drop, intelligently routed.            ┌─────────────┐ │
│   AI-powered blood management connecting       │  hero image  │ │
│   donors, banks & hospitals in real time.      │  / animated  │ │
│   [Become a donor]  [Request blood ▸]          │  stat ticker │ │
│                                                └─────────────┘ │
├──────────── LIVE STATISTICS (public stats API, 60s cache) ─────┤
│  ▣ 12,480 donors   ▣ 3,214 units   ▣ 96 hospitals  ▣ 91% match │
├──────────── PLATFORM OVERVIEW ─────────────────────────────────┤
│  [icon] Donors      [icon] Blood banks     [icon] Hospitals    │
│  3-step cards: register → get matched → save lives             │
├──────────── KEY FEATURES (6-card grid) ────────────────────────┤
├──────────── AI CAPABILITIES (4 cards + mini forecast chart) ───┤
├──────────── SUCCESS STORIES (carousel) ── TESTIMONIALS ────────┤
├──────────── CTA BAND: "Be the reason someone lives." ──────────┤
│ FOOTER: links · contact · privacy · emergency hotline (sticky  │
│         red [Emergency] button bottom-right on mobile)         │
└────────────────────────────────────────────────────────────────┘
```

Notes: emergency request reachable in ≤ 1 click from anywhere; stats animate on scroll-into-view; Lighthouse perf ≥ 85 → hero image responsive `srcset`, stats lazy.

## 2. Login

```
┌──────────── split layout ────────────┐
│  left 45%: brand panel (crimson      │   right 55%:
│  gradient, rotating impact stats)    │   ┌  Welcome back  ┐
│  hidden on mobile                    │   │ Email    [____]│
│                                      │   │ Password [____]│
│                                      │   │ [Sign in]      │
│                                      │   │ Forgot password│
│                                      │   │ ── or ──       │
│                                      │   │ New here? Sign │
│                                      │   │ up as donor    │
└──────────────────────────────────────┘
```

Notes: generic error ("email or password incorrect"); lockout message after 5 fails shows `Retry-After`; on success redirect by role (donor → `/donor`, BB → `/bank`, …).

## 3. Register

```
Step 1 of 3  ●──○──○
[ I am a: ◉ Donor  ○ Patient ]          ← role first; admins are onboarded, not self-served
Step 2: account (name, email, phone, password + strength meter)
Step 3 (donor only): blood group (self-declared, "verified later"),
       DOB, gender, weight, city/district + [📍 use my location],
       alert consent toggle + radius slider (default 25 km)
[Create account] → "check your email" screen with resend (rate-limited)
```

## 4. Forgot Password

Single card: email field → uniform success message (no enumeration) → reset page (token in URL): new password + meter, confirm → "all sessions signed out, log in again".

## 5. Donor Dashboard (`/donor`)

```
┌ AppShell: [sidebar: Dashboard·History·Camps·Alerts·Chat] [topbar: ⌘ 🔔 avatar] ┐
│ ┌──────────────────────────────┐ ┌──────────────────────────────┐ │
│ │ ELIGIBILITY HERO             │ │ ▣ Total donations: 7         │ │
│ │ ✅ You can donate today      │ │ ▣ Lives impacted: ~21        │ │
│ │ (or ⏳ Eligible in 23 days — │ │ ▣ Last donation: 12 Mar 2026 │ │
│ │  reminder set)               │ │ ▣ Blood group: O−  ✓verified │ │
│ │ [Find a camp near me]        │ └──────────────────────────────┘ │
│ └──────────────────────────────┘                                  │
│ ┌ ACTIVE EMERGENCY ALERTS (if any — top priority slot) ────────┐ │
│ │ 🚨 O− needed · ~4 km · City Hospital area · needed by 18:00  │ │
│ │    [Accept — I can donate]   [Decline]                       │ │
│ └───────────────────────────────────────────────────────────────┘ │
│ ┌ UPCOMING CAMPS (list, distance-sorted) ┐ ┌ DONATION TIMELINE ┐ │
│ │ Sat 20 Jun · Rotary Club · 2.1 km      │ │ ◔ sparkline +     │ │
│ │ [Register]                              │ │ last 5 donations  │ │
│ └─────────────────────────────────────────┘ └───────────────────┘ │
│                                  [💬 chatbot bubble bottom-right] │
└────────────────────────────────────────────────────────────────────┘
```

Mobile: single column, eligibility hero first, alert card sticky below topbar when active.

## 6. Hospital Dashboard (`/hospital`)

```
│ ▣ Open requests: 4   ▣ Awaiting pickup: 1   ▣ Fulfilled (30d): 23 │
│ ▣ Avg fulfillment: 5.2h                       [+ New request]     │
│ ┌ OPEN REQUESTS ▤ (status, priority pulse, SLA countdown,       ┐ │
│ │  needed-by, assigned bank, live ●)              row→detail    │ │
│ └─────────────────────────────────────────────────────────────────┘ │
│ ┌ NEARBY AVAILABILITY (live) ──────────────┐ ┌ REQUEST TREND ◔ ┐ │
│ │ heat-grid: rows=banks, cols=blood groups │ │ 30-day line     │ │
│ │ cell=count, color=vs threshold; stale>60s │ └─────────────────┘ │
│ │ flagged ⚠                                 │                     │
│ └───────────────────────────────────────────┘                     │
```

Request detail (drawer): status timeline (every transition + actor), reserved units count, compatibility-options panel, cancel button (with reservation-release warning).

## 7. Blood Bank Dashboard (`/bank`)

```
│ ▣ Units available: 312  ▣ Expiring ≤7d: 14 ⚠  ▣ Pending requests: 6 │
│ ▣ Today's collections: 9                                            │
│ ┌ STOCK BY GROUP (8 mini-cards: count vs min threshold,           ┐ │
│ │  green/amber/red bar)  O+ ▓▓▓▓ 84 · O− ▓ 6 ⚠ · A+ ▓▓▓ 51 ...   │ │
│ └────────────────────────────────────────────────────────────────────┘ │
│ ┌ SHORTAGE RISK STRIP (AI-3) ────────────────────────────────────┐ │
│ │ 🔴 O− CRITICAL ~4 days  [Generate campaign] [Acknowledge]      │ │
│ │ 🟠 AB− HIGH ~9 days     model v1.3 · updated 03:00             │ │
│ └─────────────────────────────────────────────────────────────────┘ │
│ ┌ REQUEST INBOX ▤ (priority-sorted, [Approve][Reject]) ┐ ┌ FEFO ┐ │
│ │                                                       │ │ next │ │
│ │                                                       │ │ 10 to│ │
│ │                                                       │ │expire│ │
│ └───────────────────────────────────────────────────────┘ └──────┘ │
```

Approve flow (dialog): FEFO-suggested units pre-checked → confirm → optimistic-lock conflict shows inline "unit taken, re-suggested" without losing the dialog.

## 8. Super Admin Dashboard (`/admin`)

```
│ ▣ Donors 12,480 (↑3%)  ▣ Active 7,912  ▣ Units 3,214  ▣ Hospitals 96 │
│ ▣ Emergencies (7d): 41  ▣ Critical groups: O−, AB−                   │
│ ┌ AI RECOMMENDATIONS FEED ───────────────────────────────────────┐  │
│ │ • AB− projected critical in 5 days (Khurda) → [view] [campaign]│  │
│ │ • Donor retention dropped 4% in Cuttack → [behavior dashboard] │  │
│ └────────────────────────────────────────────────────────────────┘  │
│ ┌ PLATFORM DEMAND VS SUPPLY ◔ ┐ ┌ TENANT HEALTH ▤ ──────────────┐  │
│ │ 90-day dual line            │ │ banks/hospitals, status,      │  │
│ └─────────────────────────────┘ │ pending verifications [Verify]│  │
│ quick links: Users · AI Monitor · Audit · Reports                  │
```

## 9. Emergency Response Center (`/emergency`)

```
│ [⏱ live clock]  ▣ Open: 3  ▣ Median match: 11m  [+ Log request]     │
│ ┌ KANBAN (WebSocket-live) ──────────────────────────────────────────┐│
│ │ NEW(1)        MATCHING(1)      RESPONDING(1)      FULFILLED(today)││
│ │ ┌──────────┐  ┌───────────┐   ┌─────────────┐    ┌────────────┐  ││
│ │ │O− ·2u    │  │B+ ·1u     │   │A− ·3u       │    │ ...        │  ││
│ │ │City Hosp │  │ranked 18  │   │wave1: 4/6 ✅ │    │            │  ││
│ │ │⏰ 2h left │  │donors     │   │wave2 in 6m  │    │            │  ││
│ │ │[Match ▸] │  │[Send wave]│   │[Escalate]   │    │            │  ││
│ └ └──────────┘  └───────────┘   └─────────────┘    └────────────┘  ┘│
│ ┌ DETAIL PANEL (selected card) ─────────────────────────────────────┐│
│ │ Ranked donors ▤: name·grp·km·last-donated·resp-rate·AI prob·score ││
│ │   each row expandable → score factor breakdown bars               ││
│ │ Wave controls: size [10] window [15m] ◉ auto-escalate             ││
│ │ Compatibility fallback: B− short → O− (6 units @ 2 banks) [use]   ││
│ └───────────────────────────────────────────────────────────────────┘│
```

Intake form (sheet, keyboard-first): 6 fields, smart defaults, `Ctrl+Enter` submits — designed for <60 s phone-call entry. `degraded: true` matching shows amber "rule-based ranking (AI offline)" banner.

## 10. Analytics Center (`/analytics`)

```
│ Tabs: Executive | Inventory | Demand vs Supply | Geographic |        │
│       Emergency | Campaigns | Donor Behavior        (role-filtered)  │
│ Global controls: date-range picker · tenant filter (SA) · [Export ▾] │
│ ┌ tab content = grid of ◔ charts + ▤ drill-down tables ┐            │
│ │ Inventory tab: pie (stock by group) · bar (in/out by  │            │
│ │ week) · line (availability trend) · heatmap           │            │
│ │ (collection vs expiry by week)                        │            │
│ └────────────────────────────────────────────────────────┘            │
```

Every chart: export menu, "updated at", drill-down to a filtered table view. Each tab's full layout is specified in Phase 7 alongside its query contract.

## 11. AI Insights Center (`/ai-insights`)

```
│ ┌ INSIGHT FEED (NL, newest first) ──────────────────────────────────┐│
│ │ 🔴 "AB− inventory projected critical within 5 days" → actions     ││
│ │ 🟠 "Weekend demand for O+ trends +18% vs forecast"                ││
│ └────────────────────────────────────────────────────────────────────┘│
│ ┌ DEMAND FORECAST ◔ ──────────────────┐ ┌ SHORTAGE BOARD ──────────┐ │
│ │ group selector · horizon W/M/Q ·    │ │ 8 groups × risk level    │ │
│ │ history solid + forecast dashed +   │ │ + days-until-shortage    │ │
│ │ confidence band                     │ └──────────────────────────┘ │
│ ├ model bar: Prophet v1.3 (champion, MAPE 11.8%) vs XGB v1.1 (13.2%)┤ │
│ ┌ RESPONSE PREDICTION ◔ calibration ─┐ ┌ MODEL HEALTH (SA only) ▤ ┐ │
│ └─────────────────────────────────────┘ │ drift flags · [retrain]  │ │
│                                         └──────────────────────────┘ │
```

## 12. Profile Management (`/profile`)

Two-column: left nav (Personal · Contact & Location · Medical (donor) · Security), right form panels. Security panel: change password, active sessions list with [revoke], login history (from security events). Donor medical panel shows verified-badge rules ("blood group changes require blood bank verification").

## 13. Settings (`/settings`)

Appearance (theme: system/light/dark with live preview) · Language (en, i18n-ready placeholder) · Notification preferences grid (category rows × channel toggle columns — writes `notification_preferences`) · Danger zone (deactivate account, typed confirmation).

## 14. Notification Center

```
Topbar 🔔(3) → popover: latest 5 + [See all]
/notifications page:
│ filter chips: All · Alerts · Requests · Reminders · System   [Mark all read] │
│ ▤ rows: icon · title · body preview · relative time · unread dot            │
│   click → navigates to linked entity (link_path)                            │
│ infinite scroll (paged API)                                                  │
```

New WebSocket notification → toast (4 s, action button) + badge increment + polite live-region announcement.

## 15. Campaign Management (`/bank/campaigns`)

```
│ [▤ campaigns: name·channel·status·sent·open%·click%·donations] [+ New ▾]   │
│    [+ New] options: blank | ⚡ from shortage alert                          │
│ ┌ CREATE/EDIT (3-step wizard) ─────────────────────────────────────────────┐│
│ │ 1 AUDIENCE: criteria builder (group, radius, eligibility, min AI         ││
│ │   response-prob slider) → live count "≈ 412 donors" + sample 10          ││
│ │ 2 CONTENT: channel tabs SMS(160-char counter)/Email(subject+body)/Push;  ││
│ │   [⚡ Generate with AI] → draft + rationale; fully editable; preview pane ││
│ │ 3 REVIEW & SCHEDULE: summary · [Send now] [Schedule ▾]                   ││
│ └───────────────────────────────────────────────────────────────────────────┘│
│ Detail page: funnel ◔ sent→delivered→opened→clicked→registered→donated      │
```

## 16. Audit Logs (`/admin/audit`)

```
│ filters: actor [____] action [▾] entity type [▾] entity id [____]          │
│          date range [____]                              [Export CSV]       │
│ ▤ time · actor (name+role) · action chip · entity · ip · request-id        │
│   row expand → before/after JSON diff viewer (added/removed highlighted)   │
│ tabs: Audit | Security events (event type chips, failed-login clusters)    │
```

Server-side pagination/filtering (5M-row table); BB/HA see the same UI scoped to their tenant.

## 17. Reports & Export Center (`/admin/reports`)

```
│ ┌ report cards grid ─────────────────────────────────────────────┐         │
│ │ 📊 Inventory summary   📋 Donations register   🚑 Requests &    │         │
│ │ fulfillment   📣 Campaign performance   👥 Donor activity      │         │
│ │ each: date-range + scope filters → [Generate CSV] [Generate PDF]│        │
│ └─────────────────────────────────────────────────────────────────┘         │
│ ▤ RECENT EXPORTS: report · params · requested by · when · [Download]       │
│ (generation async for big ranges → row status PROCESSING → READY)          │
```

---

## Cross-cutting wireframe rules

1. **Loading**: skeleton screens shaped like final content (never spinners on dashboards); table skeleton = 5 ghost rows.
2. **Empty states**: illustration + explanation + primary action (§5 design-system).
3. **Errors**: inline problem-detail message + retry; full-page error boundary only for route-level failure.
4. **Live data**: every WebSocket-fed component shows a `● live` / `○ reconnecting (polling)` indicator; rows flash on update.
5. **Mobile (<768 px)**: sidebar → bottom tab bar (4 items + More sheet); tables → card lists with the 3 most important fields; kanban → swipeable columns; dialogs → full-screen sheets.
6. **Confirmation**: destructive actions (discard unit, cancel request, deactivate) require typed/checkbox confirmation and state the consequence ("releases 2 reserved units").
