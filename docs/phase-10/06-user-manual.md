# User Manual

A role-by-role guide to using BloodLink AI. Every authenticated screen shares the same
chrome: a left sidebar (role-specific), a top bar with a notification bell (🔔),
theme toggle, settings, and sign-out. Status colors mean the same thing everywhere
(green = healthy/fulfilled, amber = warning/urgent, red = critical/expired).

---

## 1. Getting Started (all users)

1. **Register** at `/register` — choose Donor or Patient (blood banks, hospitals and
   operators are onboarded by an administrator).
2. **Verify your email** via the link sent to your inbox.
3. **Log in** — you're routed to your role's home screen automatically.
4. **Forgot your password?** Use the link on the login page; a reset email is sent and
   all existing sessions are signed out when you reset.

## 2. Donor

**Dashboard** — your eligibility status (✅ eligible / ⏳ deferred until a date), total
donations, estimated lives impacted, and any active emergency alerts you can accept or
decline in one tap.

**Eligibility** — the dashboard shows whether you can donate today and why. You can also
use the public **Eligibility Checker** any time.

**Camps** — browse published donation camps near you, sorted by distance.

**Alerts** — emergency requests for your blood group nearby. Accepting shares only your
response (never your phone number — the platform contacts you). Declining is penalty-
free.

**Profile** — keep your city, weight, alert radius and alert consent current so matching
works. (Your blood group is verified by a blood bank and isn't self-editable.)

**Chatbot** — ask donation questions (eligibility, process, compatibility). It won't give
medical advice — for that, see a doctor.

## 3. Blood Bank Admin

**Dashboard** — total available units, units expiring within 7 days, the open request
inbox count, and an AI shortage-risk strip.

**Inventory** — every unit with status and expiry, FEFO-ordered (soonest expiry first).
Filter by group and status.

**Collections** — record a donation: it creates a unit and sends it to testing. The
unit's blood group comes from the verified donor record.

**Testing** — for each unit awaiting screening, enter the five test results together.
All-pass clears it to available inventory (with an expiry date); any fail discards it
with a reason.

**Requests** — incoming and nearby pending requests. **Approve** opens a dialog of
available units (FEFO-ordered) to reserve; if another bank grabs a unit first, the list
refreshes and you re-select (your work isn't lost). **Distribute** issues reserved units
to the hospital. **Reject** with a reason keeps the request visible to other banks.

**Camps** — create and publish donation drives.

**Campaigns** — generate AI-drafted donor outreach from a shortage alert; review/edit the
copy and audience, then schedule.

**Analytics / AI Insights** — inventory, demand-vs-supply, donor behaviour; forecasts and
shortage board.

## 4. Hospital Admin

**Dashboard** — open requests, awaiting-pickup, fulfilled counts.

**Requests** — **+ New request**: choose group, component, units, priority, and needed-by.
Marking a request **CRITICAL** immediately notifies emergency operators and starts AI
donor matching. The list updates live as banks act.

**Request detail** — a status timeline of every transition with timestamps; cancel a
pending/approved request (reserved units are released).

**Availability** — live aggregate stock across blood banks (counts per bank, sorted by
distance).

## 5. Emergency Operator

**Emergency Center** — a live queue of open critical requests. Select one and **Run AI
match** to get a ranked donor list. Each donor shows a score breakdown (distance, days
since last donation, response rate, AI-predicted response probability). If the AI service
is offline, ranking is rule-based and flagged.

**Send alert wave** — select donors and dispatch an alert wave; responses appear live.
The donors' contact details are never shown to you — the platform mediates contact.

## 6. Super Admin

**Dashboard** — platform-wide KPIs (donors, units, hospitals, emergencies, critical
groups) with an AI recommendation feed.

**Users / Tenants** — onboard and manage blood banks and hospitals; manage users.

**Analytics / AI Insights** — global dashboards and forecasts.

**Audit & Reports** — searchable audit and security logs; report exports.

## 7. Patient

**My Requests / New Request** — submit and track blood requests. You can also use the
public **Emergency Request** form (no account needed) and track status with the tracking
code you receive.

## 8. Notifications

The bell (🔔) shows unread count and updates live. Open the **Notification Center** to
read, filter, and mark items read; clicking a notification jumps to the related screen.

## 9. Settings & Accessibility

**Settings** → appearance (System / Light / Dark). The interface is keyboard-navigable,
screen-reader friendly (charts carry text summaries), and responsive from mobile to
desktop. Status is always conveyed by label as well as color.

## 10. Tips

- **Tracking a public request:** keep the `BL-XXXXXXXX` code; check status at
  `/track/<code>`.
- **Staying matchable as a donor:** keep alert consent on and your location current.
- **Reading the emergency board:** color encodes time-to-needed-by; the pulse marks
  CRITICAL.
