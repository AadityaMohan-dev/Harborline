# Harborline Hackathon Demo Runbook

## What this demo shows

Harborline gives dispatchers one place to review container status, compare truck
and driver recommendations, confirm an assignment, coordinate a gate
appointment, and record shipment milestones. The goal is to demonstrate a
better-coordinated workflow, not claim that road congestion or driver shortages
have been solved.

**Be explicit:** the included containers, fleet, status history, and integration
profiles are synthetic demo data. There is no live GPS feed or real ERP, port,
CFS, or ICD connection.

## Before demo day

- [ ] Confirm Java 21, PostgreSQL, Gradle, and Node.js 20+ are available.
- [ ] Use a dedicated demo PostgreSQL database. Seeded fixtures are repeatable,
  but demo actions such as assignments and milestones persist; don't rely on
  restarting the app to undo them.
- [ ] Configure the backend database connection and bootstrap Admin as described
  in [backend/README.md](./backend/README.md). Keep passwords in a private
  password manager or deployment secret store, never in this file or source
  control.
- [ ] Start the backend and verify that it has connected to PostgreSQL and
  completed startup. The API should be available at
  `http://localhost:8080/api/v1`.
- [ ] From `frontend/`, run `npm ci` once, then `npm run dev`. Open the Vite URL
  shown in the terminal (normally `http://localhost:5173`).
- [ ] Sign in with the private demo Admin credentials. Bootstrap environment
  variables only create an Admin when that database has no enabled Admin; they
  do not reset an existing password.
- [ ] On the Operations board, choose a `READY_FOR_PICKUP` container that has
  at least one truck/driver match. Note its container ID for the presenter.
- [ ] Create or verify a future gate window with capacity for the demo booking.
  Windows are manually configured in Harborline and are not synchronized with
  a real terminal.
- [ ] If showing the customer view, prepare a Customer Read-only account scoped
  to a customer name already present on a demo shipment. Do not depend on email
  delivery; it is disabled by default.
- [ ] Rehearse once end-to-end. Use a separate demo database or restore a known
  demo snapshot before another run; do not reset a shared or valuable database.
- [ ] Capture actual screenshots or a short recording as a fallback. Do not
  create visuals or performance numbers that imply unmeasured results.

## Suggested 4-minute walkthrough

### 0:00–0:30 — Set the context

“Dispatchers often coordinate containers, small transporters, and gate
appointments across calls, messages, and spreadsheets. Harborline prototypes a
shared operations workflow so the team can see what is ready, make a documented
dispatch decision, and keep shipment status together.”

### 0:30–1:15 — Show container visibility

On **Operations**, point out the status summary, searchable/paginated container
board, status source, and update time. Open the prepared pickup-ready container.
Say that the current data is synthetic, not a live port feed.

### 1:15–2:15 — Show dispatcher-controlled matching

Review the truck/driver recommendations and their fit. Select a suitable option,
check the approval confirmation, and confirm the assignment. Explain that
Harborline recommends; the dispatcher makes the final decision. If choosing a
lower-ranked option, enter a clear override reason.

### 2:15–3:00 — Coordinate the gate

Open **Gate appointments**, select the confirmed job, and book the prepared
future window. Explain that capacity conflicts are checked within Harborline,
but windows are manually entered and are not actual port-issued slots.

### 3:00–3:40 — Update the shipment

Open **Milestones**, record a valid next milestone and ETA if appropriate, then
show the resulting status/ETA in the prepared Customer Read-only account. State
that this is an authenticated scoped view, not a public tracking link.

### 3:40–4:00 — Close with measurement

Show **Reports** and explain which activity is available now. Close by naming
the pilot measures to validate with real data: dwell time, gate waiting,
detention/demurrage, transporter adoption, and ETA accuracy. Do not present
synthetic values as measured improvements.

## Demo-day recovery checklist

- **Can't sign in:** confirm the frontend is using the expected backend/database
  and that the Admin account is enabled. Bootstrap variables do not change
  existing accounts.
- **No eligible matching option:** choose another pickup-ready container with a
  visible match; don't force an incompatible assignment.
- **No bookable gate time:** create a future window with free capacity, then
  retry the booking.
- **Customer view is empty:** verify that the account's customer scope exactly
  matches a demo shipment's customer name.
- **Backend is unavailable:** check backend startup logs and PostgreSQL
  connectivity. The frontend intentionally does not invent placeholder
  operational data when the API is unavailable.
- **Network/demo environment fails:** use the rehearsed local setup or the
  fallback recording, and be transparent that it is a prototype.

## Boundaries to tell judges plainly

- Integration profiles simulate normalized status events; they are not partner
  connections.
- Status history and dwell figures in the seeded dataset are illustrative, not
  live tracking or independently measured outcomes.
- Gate windows are manually configured, with capacity enforced only inside this
  application.
- Matching is dispatcher-reviewed, not autonomous.
- A production pilot still needs partner API contracts, approved authentication,
  trusted operational data, security hardening, and agreed KPI definitions.

