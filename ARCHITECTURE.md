# Trucking Platform Architecture

## Architecture and stack decisions

### Recommended shape

Build a **modular monolith** for the pilot: one Spring Boot API, one React operations app, and one relational database. Keep clear module boundaries so components can be separated later if scale or ownership requires it.

- **Backend:** Java 21, Spring Boot REST APIs, validation, and role-based authorization.
- **Frontend:** React and TypeScript for operations. A mobile-friendly driver experience and customer tracking view can begin as responsive web experiences.
- **Database:** PostgreSQL for operational records, event history, assignments, appointments, and audit data.
- **Background work:** Start with a database-backed outbox and worker for integration retries and notifications. Add a message broker only when throughput or delivery requirements justify it.
- **Integrations:** Use adapters for ERP, port, CFS, and ICD systems; do not couple external payloads to the core domain model.
- **Polyglot exception:** None recommended for the pilot.

The current prototype covers container visibility, a source-attributed status timeline, minimum transporter/vehicle/driver onboarding, explainable match recommendations, dispatcher-confirmed assignments, local-account authentication with role enforcement, and a mock normalized status-event feed. The feed simulates ERP, port, CFS, and ICD/yard categories; it is not a live partner connector. Deterministic synthetic records are persisted in PostgreSQL; they are not real partner data or live tracking. The demo currently requires a driver and truck to share a transporter; validate that assumption during discovery.

## Feature breakdown and task matrix

| Feature | Owner | Deliverables | Depends on |
|---|---|---|---|
| F1: Platform foundation | Tech Lead + Backend Dev | PostgreSQL schema and migrations, durable operational records, audit trail, shared API error conventions | None |
| F1a: Identity and roles | Tech Lead + Backend Dev | Local session authentication, bootstrap admin, user administration, role checks and scoped access | Initial role policy agreed; company identity provider remains undecided |
| F2: Container visibility and status history | Backend + Frontend Dev | Database-filtered paginated container list/detail, status timeline, dwell dashboard, source and freshness display; bounded 20-second client GET cache | F1 |
| F3: Transporter and fleet onboarding | Backend + Frontend Dev | Transporter, vehicle, and driver records; eligibility and availability management | F1 |
| F4: Dispatch and match recommendations | Backend + Frontend Dev | Explainable truck/driver recommendations, manual confirmation, override reason and audit record | F2, F3 |
| F5: Gate appointments | Backend + Frontend Dev | Manually configured 30-minute capacity windows, first-come booking/cancellation, role-scoped access, and utilization view | F3, F4, F1a |
| F6: Milestones, ETA, and notifications | Backend + Frontend Dev | Role-scoped manual milestone updates, ETA source/freshness, customer email opt-in, durable SMTP outbox and delivery status | F2, F4, F1a |
| F7: ERP and partner integrations | Backend Dev; specialist only if justified | Import/API adapters, idempotency, retries, reconciliation, integration health and error queue | F1, F2; partner access confirmed |
| F8: Reports and pilot measurement | Backend + Frontend + QA | Initial snapshot API/UI covers status counts, reported dwell, recorded transit duration, and assignment activity; detention, gate wait, on-time, adoption, and ETA accuracy await source data and KPI definitions | F2–F7; KPI definitions and partner inputs required for full measurement |
| F9: End-to-end verification | QA / Integration Dev | Contract tests, workflow tests, reconciliation and rollout checklist | F1–F8 |
| F10: Mock source event feed | Backend + Frontend + QA | Admin/Dispatcher-only Demo integrations screen and normalized event endpoint for ERP, port, CFS, and ICD/yard categories; source-event deduplication, event history, and stale-event protection | F1, F2, F1a |

### Implemented pilot access policy

| Role | Access |
|---|---|
| Admin | Manage accounts and configuration; full operational and fleet access |
| Dispatcher | View operational containers and manage match/assignment workflows |
| Fleet Manager | Manage transporters, vehicles, and drivers |
| Transporter Operator | Manage only its own transporter fleet and view only jobs assigned to that transporter |
| Customer Read-only | View status and ETA only for shipments linked to the account's customer scope |

Local accounts use BCrypt password hashes, server-side sessions, and CSRF tokens. Bootstrap the first administrator through environment variables. Customer ownership currently matches the synthetic `customerName` string; replace this with a normalized company relationship before loading real customer data. Production SSO, rate limiting, and deployment hardening remain outstanding.

## Orchestrator plan

### System boundaries

Keep domain modules distinct inside the backend:

- `identity`: users, roles, transporter membership
- `fleet`: transporters, vehicles, drivers, availability
- `containers`: container records, locations, status events, dwell calculations
- `dispatch`: assignments and match recommendations
- `appointments`: capacity, slots, booking, and allocation audit
- `integrations`: partner adapters, import reconciliation, retry state
- `notifications`: templates, preferences, delivery records
- `reporting`: KPI definitions and read models

The React application consumes these through typed API clients. The UI must not call partner systems directly.

### Shared data and event rules

Use opaque internal IDs and retain partner IDs separately. Store timestamps as UTC instants; keep the relevant location and timezone for display and slot rules.

Core records should include:

- `Shipment`, `Container`, `Location`, `StatusEvent`
- `Transporter`, `Vehicle`, `Driver`
- `Assignment`, `Appointment`, `ETA`
- `Charge`, `IntegrationRecord`, `NotificationDelivery`, `AuditEvent`

A status event should retain its source, source event ID, event time, received time, status, location, and any correction or override details. The latest status shown in the UI is a projection of that history, not the only stored value. Deduplicate partner updates using a source and external event ID. Define conflict and reconciliation policy during discovery rather than silently accepting whichever update arrives last.

### API direction

Keep the existing `/api/v1` naming and camelCase JSON convention. Extend the current contract with APIs such as:

- `GET /containers`, `GET /containers/{id}`, `GET /containers/{id}/events`
- `GET /dashboard/summary`
- `GET /containers/{id}/matches`
- `POST /assignments`, `GET /assignments/{id}`
- `GET/POST /transporters`, `/vehicles`, and `/drivers`
- `GET/POST /gate-windows`, `GET/POST /appointments`, and `DELETE /appointments/{id}`
- `POST /containers/{id}/milestones`
- `GET/PUT /customer/notification-preferences`, `GET /admin/notification-deliveries`
- `GET /tracking/{token}` for a restricted customer-facing view
- `GET /reports/...` for agreed pilot metrics

Retain the prototype's useful behavior: assignment is dispatcher-confirmed, non-top matches require a reason, and stale/source-attributed status must not be presented as guaranteed live. Add authentication before exposing operational data beyond local development.

### Critical consistency controls

- Confirm assignment and reserve vehicle/driver availability in one database transaction; prevent double assignment with database constraints or optimistic locking.
- Reserve a gate slot atomically against its capacity.
- Record manual status corrections, slot exceptions, and match overrides with actor, timestamp, and reason.
- Keep external side effects—partner updates and notifications—outside the core transaction using an outbox, with retry and visible failure state.
- Start matching as explainable recommendations. Do not automatically dispatch until data quality and pilot outcomes support that change.

## Proposed developer deliverables

These are proposed assignments, not work already performed.

- **F1/F2 — Backend Dev:** schema, migrations, role checks, container/status APIs, dwell calculation, validation and tests. **Frontend Dev:** operations dashboard, filters, status timeline, source/freshness indicators, loading/error states.
- **F3/F4 — Backend Dev:** onboarding and availability APIs, match scoring, assignment transaction and audit. **Frontend Dev:** onboarding forms and dispatcher confirmation/override flow.
- **F5/F6 — Backend Dev:** capacity-aware appointment service, milestone and ETA handling, outbox and notification delivery records. **Frontend Dev:** slot booking, driver updates, tracking view and notification state.
- **F7 — Backend Dev:** partner adapters, idempotency, reconciliation, retry handling and health reporting. Activate a specialist only if a concrete integration or infrastructure need warrants it.
- **F8/F9 — QA / Integration Dev:** test the full booking-to-delivery flow, API/UI contract compatibility, concurrency cases, and metric definitions against known sample data.

## Review, risks, and verification checklist

### Rollout order

1. **Discovery:** Select one corridor; confirm operating roles, source systems, slot ownership/rules, partner access, and baseline KPI definitions. Public research has not confirmed an accessible source-specific API contract.
2. **Foundation:** Implement PostgreSQL, durable operational records, audit events, migrations, and role enforcement. Confirm identity-provider and customer-organization models before the controlled pilot.
3. **Visibility and onboarding:** Add container event history and transporter/fleet records; reconcile imported data with source systems.
4. **Dispatch pilot:** Use matching recommendations and human-approved assignments; measure availability correctness and override rates.
5. **Appointments and milestones:** The appointment MVP uses operator-entered gate capacity, 30-minute windows, and first-come allocation with an atomic capacity check. F6 adds manual shipment milestones, ETA freshness, customer email opt-in, and an SMTP outbox; SMS/WhatsApp and public links are deferred.
6. **Integrations and notifications:** Configure the approved SMTP service locally before enabling email delivery. Add partner feeds and any later approved channels with retries, health visibility, and fallback procedures.
7. **Controlled pilot and reports:** Run alongside current operations, compare against baseline, then decide whether to expand.

### Risks and verification

- **Unknown source quality or access:** Prove data ownership, API access, update frequency, and reconciliation rules before promising live visibility.
- **Unfair or disputed slots:** Publish the allocation policy, audit exceptions, and review outcomes by transporter. Online booking alone does not ensure fairness.
- **Duplicate assignments or overbooked slots:** Add concurrent request tests and database-level protection, not just UI checks.
- **Stale or misleading ETAs:** Show estimate time and source/freshness; measure accuracy against actual milestones.
- **Adoption and connectivity:** Validate onboarding and driver updates on common phones and weak connections; provide a supported fallback.
- **Sensitive data exposure:** Verify role-based access, least privilege, tracking-link expiry/revocation, audit coverage, and retention.
- **Misleading success metrics:** Agree event boundaries and exclusions for dwell, gate waiting, detention, turnaround, and ETA accuracy before pilot measurement.

### Discovery decisions still required

1. Which corridor and partners are in the pilot?
2. What ERP, port, CFS, and ICD access is available?
3. Before partner integration, which terminal system is authoritative for gate capacity, and do its allocation rules differ from the pilot's manual first-come policy?
4. Which SMS/WhatsApp channels and providers are approved after the pilot's email-first slice?
5. What are the baseline measurement definitions and pilot success thresholds?
6. Which contact/compliance details are required for transporter, vehicle, and driver onboarding, and can a driver be dispatched across transporter boundaries?

Set numeric targets after collecting and validating the baseline.

The initial dispatcher, transporter, fleet-manager, admin, and customer permissions are now implemented for a local-password pilot. Before a controlled or public pilot, select the identity provider, replace demo-name customer scoping with stable customer IDs, verify account provisioning and recovery, enable HTTPS-only cookies, and complete security/operational hardening.
