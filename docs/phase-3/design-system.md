# BloodLink AI — Design System (Phase 3)

Implementation target: TailwindCSS 4 + ShadCN UI. Tokens are defined as CSS custom properties consumed by Tailwind's theme — exactly the variables ShadCN expects, so generated components theme automatically in both modes.

---

## 1. Brand & Design Principles

1. **Calm urgency** — this product handles emergencies; the UI must convey priority without panic. Red is reserved for blood/critical semantics, never for decoration.
2. **Glanceable state** — every dashboard answers its core question (can I donate? is stock OK? is the emergency handled?) within one screen, no scrolling, no clicking.
3. **Trust through clarity** — AI outputs always show *why* (score breakdowns, confidence, sources). No unexplained magic numbers.
4. **One system, five portals** — portals differ by navigation and data, never by visual language. A status badge means the same thing everywhere.
5. **Enterprise density with breathing room** — data tables and charts are dense; page chrome is generous.

## 2. Color Tokens

### 2.1 Core palette (CSS variables, HSL — ShadCN convention)

| Token | Light | Dark | Use |
|---|---|---|---|
| `--background` | `0 0% 100%` | `222 47% 7%` | page background |
| `--foreground` | `222 47% 11%` | `210 40% 96%` | primary text |
| `--card` | `0 0% 100%` | `222 44% 10%` | cards, panels |
| `--muted` | `210 40% 96%` | `217 33% 14%` | subtle fills |
| `--muted-foreground` | `215 16% 44%` | `215 20% 62%` | secondary text |
| `--border` | `214 32% 91%` | `217 33% 18%` | borders, dividers |
| `--primary` | `350 80% 44%` | `350 84% 56%` | **BloodLink crimson** — CTAs, active nav |
| `--primary-foreground` | `0 0% 100%` | `0 0% 100%` | text on primary |
| `--secondary` | `217 91% 35%` | `217 91% 65%` | links, info accents (clinical blue) |
| `--ring` | `350 80% 44%` | `350 84% 56%` | focus rings |
| `--destructive` | `0 72% 42%` | `0 72% 52%` | destructive actions (distinct from brand crimson by hue 0 vs 350) |

### 2.2 Semantic status colors (identical meaning across all portals)

| Token | Light / Dark | Meaning |
|---|---|---|
| `--success` | `142 71% 35%` / `142 60% 45%` | fulfilled, eligible, passed, healthy stock |
| `--warning` | `38 92% 44%` / `38 92% 55%` | expiring soon, URGENT, MEDIUM risk, partially fulfilled |
| `--danger` | `0 72% 42%` / `0 72% 55%` | CRITICAL, shortage, failed screen, expired |
| `--info` | `199 89% 40%` / `199 89% 58%` | informational, in-progress states |

**Status → color mapping (canonical, used by `<StatusBadge>`):**

| Domain | success | info | warning | danger | muted |
|---|---|---|---|---|---|
| Unit status | AVAILABLE | TESTING, RESERVED | expiring ≤ 7 d | EXPIRED, DISCARDED | COLLECTED, DISTRIBUTED |
| Request status | FULFILLED | PENDING, APPROVED | PARTIALLY_FULFILLED | REJECTED | CANCELLED |
| Priority | — | ROUTINE | URGENT | CRITICAL (+ pulse animation) | — |
| Shortage risk | LOW | — | MEDIUM, HIGH | CRITICAL | — |
| Eligibility | ELIGIBLE | — | DEFERRED (until date) | PERMANENTLY DEFERRED | — |

### 2.3 Blood group palette (categorical, color-blind-safe, used in every chart)

| Group | Hex | | Group | Hex |
|---|---|---|---|---|
| O+ | `#D7263D` | | O− | `#8C1127` |
| A+ | `#1B6CA8` | | A− | `#0E3E61` |
| B+ | `#2E9E5B` | | B− | `#176138` |
| AB+ | `#B8860B` | | AB− | `#6E5206` |

Positive = bright shade, negative = dark shade of the same hue → group families are recognizable even in grayscale. Charts always pair color with a text label (never color alone — a11y).

## 3. Typography

| Role | Font | Size/weight scale |
|---|---|---|
| UI & body | **Inter** (variable) | `text-sm` 14/20 default body in portals; `text-base` 16/24 public site |
| Display / marketing | **Inter** tight tracking | hero `text-5xl/600`, section `text-3xl/600` |
| Numeric (KPIs, tables) | Inter with `font-variant-numeric: tabular-nums` | KPI `text-3xl/700`; table cells `text-sm` |
| Code/IDs (unit numbers, tracking codes) | **JetBrains Mono** | `text-xs`/`text-sm` |

Heading rhythm: `h1` 30/600 · `h2` 24/600 · `h3` 20/600 · `h4` 16/600. Line length capped at `max-w-prose` for content pages.

## 4. Spacing, Radius, Elevation, Motion

- **Spacing**: Tailwind 4-pt scale; page gutter `px-4 md:px-6 lg:px-8`; card padding `p-4 md:p-6`; dashboard grid gap `gap-4 lg:gap-6`.
- **Radius**: `--radius: 0.5rem`; cards/dialogs `rounded-lg`, badges/inputs `rounded-md`, avatars/pills `rounded-full`.
- **Elevation**: borders-first (enterprise look). `shadow-sm` cards, `shadow-md` popovers, `shadow-lg` dialogs/command palette only.
- **Motion**: 150 ms ease-out micro-interactions; 200 ms dialog/sheet enter; CRITICAL badge pulse 2 s loop; live-update rows flash `--info`/10% for 1 s on WebSocket change. All animation honors `prefers-reduced-motion` (pulse → static bold ring).

## 5. Iconography & Illustration

- **Lucide** icons (ShadCN default), `size-4` inline / `size-5` nav. Domain mapping fixed app-wide: `Droplets` blood/inventory · `HeartHandshake` donation · `Siren` emergency · `Building2` hospital · `Warehouse` blood bank · `Brain` AI · `Megaphone` campaigns · `ShieldCheck` audit/security · `Bell` notifications.
- Empty states: simple line illustration + one-sentence explanation + primary action ("No open requests — create one").

## 6. Charts (Recharts theme)

- Grid lines `--border`, axis text `--muted-foreground` 12 px, tooltip = card tokens.
- Categorical series: blood-group palette §2.3. Sequential (heatmaps): crimson ramp `#FDE8EA → #8C1127`. Forecast charts: history solid, prediction dashed, confidence band fill 12% opacity.
- Every chart: title, last-updated stamp, export menu (PNG/CSV), `<figcaption>` text summary for screen readers.

## 7. Dark Mode Strategy

- `class="dark"` on `<html>`, toggled via `<ThemeProvider>` (system / light / dark; persisted in `localStorage`).
- Tokens flip; **no component contains a literal color** — lint rule bans hex values outside `tokens.css` and the chart palette module.
- Charts read CSS variables at render so they re-theme live on toggle.
- Brand crimson lightens in dark mode (L 44% → 56%) to keep ≥ 4.5:1 contrast on dark cards.

## 8. Voice & Microcopy

- Calm, specific, actionable: "O− stock covers ~2 days. Generate a campaign?" not "Warning! Low stock!"
- Numbers carry units and timeframes ("12 units · expires in 3 days").
- AI features labeled with origin and confidence: "AI forecast · model v1.3 · ±8 units".
- Errors say what happened and what to do next; never raw codes alone.
- Donor-facing tone is warm ("You're eligible again — 3 camps near you this week"); clinical portals are neutral and terse.

## 9. Accessibility Standard (WCAG 2.1 AA)

Checklist applied to every screen (verified in Phase 8):

- [ ] Text contrast ≥ 4.5:1 (≥ 3:1 for ≥ 24 px); status badges pass in both themes
- [ ] All interactive elements keyboard-reachable; visible `--ring` focus; logical tab order; skip-to-content link
- [ ] Color never the sole signal (badges = color + label; charts = color + label/pattern)
- [ ] All form fields labeled; errors announced via `aria-describedby` + `aria-live="polite"`
- [ ] Live dashboards: WebSocket updates announced through a single polite live region (debounced) — no announcement storms
- [ ] Dialogs/sheets trap focus, restore on close, `Esc` closes (Radix gives this; we don't break it)
- [ ] Tables: proper `<th scope>`, sortable headers as `aria-sort` buttons; pagination as nav landmarks
- [ ] `prefers-reduced-motion` respected (§4)
- [ ] Touch targets ≥ 44×44 px on mobile breakpoints
- [ ] Public pages pass Lighthouse a11y ≥ 95 (PRD US-2.1)

---

*Companions: [wireframes.md](wireframes.md) · [component-hierarchy.md](component-hierarchy.md)*
