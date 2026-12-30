# Trucking Platform MVP

This isolated demo implements a vertical slice from the trucking/container platform brief: container visibility, a source-attributed status timeline, transporter/fleet onboarding, dispatcher-approved truck/driver assignment recommendations, and role-scoped gate appointments.

See [PROJECT_OVERVIEW.md](./PROJECT_OVERVIEW.md) for the problem statement, system flow, current demo limits, and future roadmap.

Hackathon materials: [demo runbook](./HACKATHON_DEMO.md) and [pitch outline](./HACKATHON_PITCH.md).

## Architecture and stack decisions

- **Backend:** Java and Spring Boot REST API.
- **Frontend:** React and TypeScript operations dashboard.
- **Application shape:** one API and one web client, split into clear backend/frontend folders for an initial corridor pilot.
- **Demo data:** deterministic synthetic PostgreSQL records for containers, transporters, vehicles, drivers, assignments, and illustrative status history; no real carrier, customer, port, or ERP records. Timeline events are not live tracking.
- **Persistence:** containers, fleet, status events, and confirmed assignments are stored in PostgreSQL; synthetic fixtures are seeded idempotently at startup.
- **Identity:** local password accounts use BCrypt-hashed credentials, CSRF-protected server sessions, and role-based API access. Roles are Admin, Dispatcher, Fleet Manager, Transporter Operator, and Customer Read-only.
- **Access boundaries:** transporter operators see only their own fleet and assigned jobs; customers see only status and ETA for shipments scoped to their customer name. These customer scopes use synthetic names pending a normalized company model.
- **Integration boundary:** an Admin/Dispatcher-only mock status-event endpoint accepts one normalized contract for ERP, port, CFS, and ICD/yard source categories. It is a simulator, not a live partner connector; gate capacity windows remain manually configured. Opt-in email notifications use a provider-neutral SMTP adapter and are disabled by default; SMS/WhatsApp and public tracking links are not included. CORS is restricted to local `localhost` and `127.0.0.1` development origins on ports 3000, 5173, and 4173. This is not suitable for production exposure.
- **Human control:** truck/driver matching is a recommendation. A dispatcher confirms each assignment, and non-top recommendations require a reason.

The shared REST contract is in [API_CONTRACT.md](./API_CONTRACT.md).

## Admin accounts on another computer

Admin accounts are stored in the application's PostgreSQL database, not in a
browser or on an individual computer.

- **Using the same Harborline deployment:** Open its web address on the other
  computer and sign in with an existing account. No new bootstrap account is
  needed. To give another person their own Admin login, an existing Admin can
  sign in and create an account with the **Admin** role from the Accounts
  screen.
- **Setting up Harborline with a new database:** Configure the backend to use
  that database, then set `BOOTSTRAP_ADMIN_EMAIL` and
  `BOOTSTRAP_ADMIN_PASSWORD` in the backend process's environment or deployment
  secret store before its first startup. Use a unique password of 12 to 128
  characters. The application creates the initial Admin only when the database
  has no enabled Admin; it hashes the password and does not apply these
  variables again after an enabled Admin exists. See
  [backend/README.md](./backend/README.md) for a local startup example.

Keep the bootstrap password and database credentials out of source control,
the frontend, and shared README files. Setting bootstrap variables on a
computer that connects to an existing database will not create or reset an
account. If an account already exists but its password is lost, this MVP has no
self-service reset flow; use an approved operator-managed recovery process.

The current demo is configured for local development and is not safe to expose
directly to other computers or the public internet. Cross-computer access
requires a properly deployed web client and backend with network access,
HTTPS, and reviewed origin/security configuration; see the production
limitations above.

## Feature slices

| Feature | User value | API/UI deliverables | Depends on |
|---|---|---|---|
| F1: Container visibility and status history | See container readiness, location, dwell, source, and freshness in one view, with a chronological history. | Paginated `GET /api/v1/containers`, `GET /api/v1/containers/{id}`, `GET /api/v1/containers/{id}/events`, `GET /api/v1/dashboard/summary`; filter and select a container. | None |
| F2: Explainable truck matching | Find available, equipment-compatible truck/driver options for a pickup-ready container. | `GET /api/v1/containers/{id}/matches`; show rank and reasons. | F1 |
| F3: Dispatcher-confirmed assignment | Assign a chosen truck and driver while validating readiness and recording overrides. | `POST /api/v1/assignments`; explicit UI confirmation and override reason. | F2 |
| F4: Transporter and fleet onboarding | Register transporters and add their vehicles and drivers for dispatch. | `GET/POST /api/v1/transporters`, `/api/v1/transporters/{id}/vehicles`, `/api/v1/transporters/{id}/drivers`; Fleet screen. | PostgreSQL foundation |
| F5: Identity and roles | Give each user least-privilege access to their assigned operational scope. | Session login/logout, admin account management, role-checked APIs, customer status/ETA view. | PostgreSQL foundation |
| F6: Gate appointments | Reserve limited gate capacity fairly and avoid conflicting reservations. | `GET/POST /api/v1/gate-windows`, `GET/POST /api/v1/appointments`, `DELETE /api/v1/appointments/{id}`; 30-minute manually configured windows, first-come capacity, role-scoped booking and cancellation. | F3, F4, F5 |
| F7: Milestones, ETA, and email | Keep customers informed using shipment updates with traceable ETA freshness and opt-in delivery. | `POST /api/v1/containers/{id}/milestones`, customer email preferences, SMTP outbox and delivery status. SMS/WhatsApp and public links are deferred. | F1, F4, F5 |
| F8: Operational reports (initial slice) | Review recorded container, transit, and transporter activity without presenting unsupported estimates as facts. | Admin/Dispatcher-only `GET /api/v1/reports/operations` and Reports screen; status counts, reported dwell values, recorded transit durations, and assignment activity. | Persisted F1–F7 records |
| F10: Mock source event feed | Demonstrate normalized status ingestion and reconciliation across ERP, port, CFS, and ICD/yard source categories. | Admin/Dispatcher-only Demo integrations screen and `POST /api/v1/integrations/mock/status-events`; source-event deduplication, chronological history, and stale-event protection. | F1, F5 |

Real partner integrations, detention costs, gate wait times, transporter on-time rates, ETA accuracy, SMS/WhatsApp notifications, and public tracking links remain subsequent rollout work. The initial report states which measures are unavailable and why. Customer and transporter scoping are MVP assumptions; review them before real company data is loaded.

## Development

Run the backend and frontend instructions in their respective directories. The backend requires a PostgreSQL database and datasource environment variables; see [backend/README.md](./backend/README.md). The frontend is configured to call the backend at `/api/v1` through the local development proxy.

## Acceptance checks

- The API and UI use the DTO names and enum values in the shared contract.
- Status history is chronological, source-attributed, and explicitly labeled as synthetic demo data.
- Demo fixtures seed idempotently; confirmed assignments and their resource reservations persist in PostgreSQL.
- Vehicles and drivers are linked to a transporter; match recommendations and assignments reject cross-transporter pairs.
- Unauthenticated API requests are rejected; role checks and transporter/customer data scopes are enforced server-side.
- Customer accounts receive only shipment status and ETA; transporter operators see only jobs assigned to their transporter.
- Admin user responses never include password hashes; state-changing requests require CSRF tokens.
- Non-ready containers cannot be assigned.
- Unavailable or equipment-incompatible truck/driver choices are rejected.
- A non-top recommendation requires an override reason.
- Gate appointments require a confirmed assignment and an available future capacity window; the backend prevents duplicate bookings and over-capacity reservations.
- Transporter Operators can book and cancel only their own jobs; Customers and Fleet Managers cannot access gate appointment APIs.
- Shipment milestones enforce valid state transitions; ETA changes expose their source and update time to customers.
- Shipment emails are queued only for opted-in customer accounts; delivery state remains visible when SMTP is unavailable.
- An end-to-end backend integration test verifies release, ranked assignment, gate booking, transit ETA, and delivered customer visibility.
- Mock source events are restricted to Admin/Dispatcher, deduplicated by source event ID, retained in history, and cannot replace a newer current status with an older event.
- Demo source profiles are labeled as simulators; they do not represent real partnerships or connect to external systems.
- Container filtering is performed before server-side pagination, page sizes are bounded, and the operations board reports totals and accessible previous/next controls.
- Milestone, gate appointment, and demo integration screens use searchable server-side container pages rather than loading the full container list.
- The frontend GET cache is in-memory, bounded, expires entries after 20 seconds, and is invalidated after successful writes and session changes.
- Admin and Dispatcher reports expose supported activity measures, identify synthetic dwell values, and explain which required metrics are not yet calculable.
- The UI displays status source and update timestamp and never labels stale/source-attributed data as guaranteed live.
- Backend and frontend tests/builds pass independently.

## Remaining pilot gates

- Select a real ERP/port/CFS/ICD source and provide its non-secret API contract, sample payloads, status mapping, and approved authentication method before implementing a production connector; public research has not confirmed an accessible source-specific API contract.
- Agree detention free-time/rate and charge sources, gate arrival/entry capture, customer delivery commitments, and ETA revision history before reporting those KPIs.
- Provision the first enabled Admin account with `BOOTSTRAP_ADMIN_EMAIL` and `BOOTSTRAP_ADMIN_PASSWORD`, then verify sign-in; existing accounts require an operator-managed reset process.
- Before loading real company data, replace name-based customer scope with stable company IDs and decide password recovery/SSO.
- Before production exposure, configure HTTPS, managed secrets, rate limits, backups, monitoring, retention, and a tested operational fallback.
# Harborline
# Harborline
