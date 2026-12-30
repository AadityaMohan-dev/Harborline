# Trucking Platform MVP API Contract

This contract scopes the current demo: container visibility and history, transporter/fleet onboarding, and dispatcher-approved truck/driver assignment. It uses synthetic demo data and is not a production integration contract.

## Conventions

- Base path: `/api/v1`
- JSON request and response bodies use camelCase.
- Timestamps are ISO-8601 UTC strings.
- IDs are opaque strings.
- Errors use `{ "timestamp": "...", "status": 409, "error": "Conflict", "message": "...", "path": "..." }`.
- Browser credentialed access is limited to local development UI origins configured by the backend: `localhost` and `127.0.0.1` on ports 3000, 5173, and 4173.
- Protected API requests use a server-side session cookie and CSRF token. This is a local-password pilot, not production SSO.
- Live partner-system integrations and public tracking links are not included in this demo slice. The mock status-event route below accepts normalized test data only. Gate windows and appointments are manually managed for the pilot and are not synchronized with terminal systems.

## Domain values

- Container statuses: `READY_FOR_PICKUP`, `AWAITING_RELEASE`, `AT_CFS`, `IN_TRANSIT`, `DELIVERED`, `EMPTY_RETURN_PENDING`
- Location types: `PORT`, `CFS`, `ICD`, `EMPTY_YARD`
- Equipment types: `STANDARD`, `REEFER`, `FLAT_RACK`, `UNKNOWN`
- Roles: `ADMIN`, `DISPATCHER`, `FLEET_MANAGER`, `TRANSPORTER_OPERATOR`, `CUSTOMER_READ_ONLY`

## Authentication and access policy

`GET /auth/csrf` is public and returns `{ "token": "..." }`, also setting the `XSRF-TOKEN` cookie. Send the returned token in `X-XSRF-TOKEN` for every state-changing request. `POST /auth/login` accepts `application/x-www-form-urlencoded` fields `email` and `password`, creates a server-side session, and returns the signed-in user without credentials. `GET /auth/me` returns the current user. `POST /auth/logout` invalidates the session and requires CSRF.

All other routes require an authenticated session. Authentication failures return `401`; role denials return `403`. Access to a specific transporter or shipment outside the user's scope returns `404` to avoid exposing its existence.

| Role | Allowed operations |
|---|---|
| `ADMIN` | Manage user accounts; all fleet and operational routes; configure gate windows; manage appointments and shipment milestones; view operational reports |
| `DISPATCHER` | View operational containers and summary; read recommendations; create assignments; configure gate windows; manage appointments and shipment milestones; view operational reports |
| `FLEET_MANAGER` | Read/manage all transporters, vehicles, and drivers |
| `TRANSPORTER_OPERATOR` | Read/manage its own fleet; view only containers assigned to its transporter; book/cancel appointments and report milestones for its assigned jobs |
| `CUSTOMER_READ_ONLY` | Read only its customer-scoped status/ETA shipments through `/customer/shipments`; control its own operational email opt-in |

## Mock source status events

The Admin/Dispatcher-only **Demo integrations** screen submits to `POST /integrations/mock/status-events`, a simulator for ERP, port/terminal, CFS, and ICD/yard status feeds. Its Demo ERP, Demo Port Terminal, Demo CFS, and Demo ICD/Yard profiles are sample labels only—not real partnerships. The route accepts a **normalized platform contract**, not vendor-specific payloads, and requires the normal authenticated session and CSRF token. It does not authenticate external partner clients and is not a production connector.

Request:

```json
{
  "sourceSystem": "CFS",
  "sourceEventId": "cfs-event-001",
  "containerNumber": "TGHU0123465",
  "status": "READY_FOR_PICKUP",
  "locationCode": "CFS-01",
  "locationName": "Mumbai CFS",
  "locationType": "CFS",
  "occurredAt": "2026-12-30T09:00:00Z"
}
```

`sourceSystem` must be `ERP`, `PORT`, `CFS`, or `ICD`. Status and location types use the domain enums above. `sourceEventId` is unique within its source system; submitting the same ID again for the same container returns `200 OK` with `duplicate: true` and does not add another history event. Reusing an accepted event ID for a different container returns `409 Conflict`. New events return `201 Created`; a missing container returns `404`; invalid input returns `400`.

Every new event is retained in the container's status history. The current status and location are updated only when `occurredAt` is strictly newer than the container's current `lastUpdatedAt`; late or equal-time events remain in history and return `currentStateUpdated: false`. This mock does not update ETA, create manual milestones, or enqueue customer notifications. Status mapping and transition rules must be agreed with each real source before connecting it.

Example response:

```json
{
  "event": {
    "id": "opaque-event-id",
    "containerId": "CTR-1010",
    "status": "READY_FOR_PICKUP",
    "location": { "code": "CFS-01", "name": "Mumbai CFS", "type": "CFS" },
    "occurredAt": "2026-12-30T09:00:00Z",
    "receivedAt": "2026-12-30T09:00:03Z",
    "source": "CFS",
    "milestone": null,
    "note": null
  },
  "sourceEventId": "cfs-event-001",
  "duplicate": false,
  "currentStateUpdated": true
}
```

### Admin user management

`GET /admin/users` lists accounts without password hashes. `POST /admin/users` creates an enabled account and returns `201 Created`. `POST /admin/users/{userId}/disable` disables an account; administrators cannot disable themselves or the last enabled administrator. There is no password-reset endpoint in this pilot.

```json
{
  "email": "operator@example.com",
  "password": "a unique password of at least 12 characters",
  "role": "TRANSPORTER_OPERATOR",
  "transporterId": "TRN-COASTAL",
  "customerName": null
}
```

Transporter operators require a valid `transporterId`; customer viewers require a `customerName` matching an existing shipment customer. Other roles must not include either scope. Initial admin provisioning is configured with `BOOTSTRAP_ADMIN_EMAIL` and `BOOTSTRAP_ADMIN_PASSWORD`; values are read only when there is no enabled administrator.

The customer scope currently uses the demo `customerName` text value and must be replaced with a stable customer-company ID before real customer data is loaded.

## Transporter and fleet onboarding

Onboarding currently captures only the fields needed by the demo dispatch workflow. It does not collect contacts, compliance documents, or authentication details.

The demo associates each driver with one transporter, and matching/assignment requires the truck and driver to share that transporter. The legacy fixture associations are synthetic and must be confirmed against pilot operating rules; cross-transporter driver arrangements are not supported by this slice.

### `GET /transporters` and `POST /transporters`

`GET` returns registered transporters for Admin and Fleet Manager roles; a Transporter Operator receives only its own transporter. `POST` accepts a transporter name and returns `201 Created` for Admin and Fleet Manager roles.

Request:

```json
{ "name": "Coastal Haulage" }
```

Response:

```json
{
  "id": "TRN-COASTAL",
  "name": "Coastal Haulage",
  "createdAt": "2026-12-30T08:15:00Z"
}
```

Names must be non-blank and at most 128 characters; duplicate names return `409 Conflict`.

### `GET /transporters/{transporterId}/vehicles` and `POST /transporters/{transporterId}/vehicles`

`GET` returns vehicles for the transporter. `POST` accepts a vehicle and returns `201 Created`.

Admin and Fleet Manager can access all transporter fleets. A Transporter Operator can access and modify only its assigned transporter.

Request:

```json
{
  "vehicleRegistration": "MH 04 AB 1234",
  "currentLocation": "JNPA",
  "distanceKm": 4.2,
  "equipmentType": "STANDARD",
  "available": true,
  "availableFrom": "2026-12-30T09:00:00Z"
}
```

Responses include `id` and `transporterId` in addition to the request fields. Registration must be unique, distance must be non-negative, and required text fields must be non-blank. Registration and current location are limited to 32 characters. `equipmentType` must be one of the equipment values above. A missing transporter returns `404`; duplicate registration returns `409`; invalid input returns `400`.

### `GET /transporters/{transporterId}/drivers` and `POST /transporters/{transporterId}/drivers`

`GET` returns drivers for the transporter. `POST` accepts a driver and returns `201 Created`.

The same role and transporter-scope rules as vehicles apply.

Request:

```json
{
  "name": "Driver 71",
  "available": true,
  "availableFrom": "2026-12-30T09:00:00Z"
}
```

Responses include `id` and `transporterId` in addition to the request fields. Driver names must be non-blank and at most 128 characters. A missing transporter returns `404`; invalid input returns `400`.

## `GET /dashboard/summary`

Returns count cards for the operations view.

Admin and Dispatcher receive global counts; a Transporter Operator receives counts for its assigned jobs only.

```json
{
  "totalContainers": 42,
  "readyForPickup": 8,
  "awaitingRelease": 5,
  "inTransit": 11,
  "averageDwellHours": 19.5
}
```

## `GET /reports/operations`

Admin and Dispatcher only. Returns a current snapshot across persisted container and assignment records:

- `containersByStatus` counts containers by status.
- `dwell.averageReportedHours` averages the stored `dwellHours` values; these are synthetic for seeded demo records and are not recalculated from event timestamps.
- `transit` includes completed trip count and average elapsed hours from a recorded, non-synthetic `IN_TRANSIT` milestone to a later `DELIVERED` milestone for the same container.
- `transporterActivity` counts confirmed assignments and assignments whose containers are currently delivered. These are activity counts, not reliability scores.
- `unavailableMetrics` explains why detention cost, gate wait time, transporter on-time rate, and ETA accuracy are not calculated. Required inputs are not currently stored.
- `dataNotes` documents the current limitations. The report has no date-range filter and includes synthetic demo fixtures.

## `GET /containers`

Admin and Dispatcher receive operational records. A Transporter Operator receives only containers with a confirmed assignment to its transporter. Customers cannot use this endpoint.

Optional query parameters:

- `status`: one of the container status values above
- `query`: case-insensitive substring match against container number, shipment reference, customer name, and location name
- `page`: zero-based page index; defaults to `0`
- `size`: requested page size from `1` to `100`; defaults to `20`

Returns a page envelope. Results are ordered by container ID ascending; filters and transporter scope are applied before pagination. Out-of-range pages return an empty `content` array and retain the requested page number.

```json
{
  "content": [{
    "id": "CTR-1001",
    "containerNumber": "TGHU0123456",
    "shipmentReference": "SHP-88201",
    "customerName": "Acme Imports",
    "status": "READY_FOR_PICKUP",
    "location": { "code": "JNPA", "name": "JNPA Terminal", "type": "PORT" },
    "lastUpdatedAt": "2026-12-30T08:00:00Z",
    "statusSource": "Terminal feed",
    "dwellHours": 6.5,
    "etaAt": null,
    "etaUpdatedAt": null,
    "etaSource": null,
    "equipmentType": "STANDARD",
    "assignmentId": null
  }],
  "number": 0,
  "size": 20,
  "totalElements": 42,
  "totalPages": 3,
  "first": true,
  "last": false
}
```

Invalid page sizes and negative page indexes return `400 Bad Request`. The source and timestamp are shown together so stale or manually entered statuses are not presented as live feeds.

The browser client keeps successful GET responses in a bounded in-memory cache for up to 20 seconds. Successful state-changing requests, login, logout, and authorization failures clear the cache. This is a per-page performance optimization, not a shared/server cache or a guarantee of real-time freshness.

## `GET /containers/{containerId}/events`

Returns the container's deterministic, chronological synthetic status history as an ascending JSON array:

```json
[
  {
    "id": "EVT-CTR-1001-1",
    "containerId": "CTR-1001",
    "status": "AWAITING_RELEASE",
    "location": { "code": "JNPA", "name": "JNPA Terminal", "type": "PORT" },
    "occurredAt": "2026-12-30T02:00:00Z",
    "receivedAt": "2026-12-30T02:05:00Z",
    "source": "Synthetic demo history"
  },
  {
    "id": "EVT-CTR-1001-2",
    "containerId": "CTR-1001",
    "status": "READY_FOR_PICKUP",
    "location": { "code": "JNPA", "name": "JNPA Terminal", "type": "PORT" },
    "occurredAt": "2026-12-30T08:00:00Z",
    "receivedAt": "2026-12-30T08:06:00Z",
    "source": "Synthetic demo history"
  }
]
```

The final event matches the container's currently displayed status, location, and last-updated timestamp. All entries and sources are synthetic demo data, not real or live tracking events. Returns `404` in the standard error format when the container does not exist.

## `GET /customer/shipments`

Customer Read-only accounts receive only their scoped shipment identifiers, status, and ETA. Location, dwell, source, equipment, and dispatcher data are omitted.

```json
[
  {
    "containerNumber": "TGHU0123456",
    "shipmentReference": "SHP-88201",
    "status": "IN_TRANSIT",
    "etaAt": "2026-12-31T10:00:00Z",
    "etaUpdatedAt": "2026-12-30T09:00:00Z",
    "etaSource": "TRANSPORTER_OPERATOR"
  }
]
```

Customer account email notifications are off by default. Customers can opt in or out through `GET /customer/notification-preferences` and `PUT /customer/notification-preferences`:

```json
{ "emailEnabled": true }
```

## Shipment milestones and ETA updates

`POST /containers/{containerId}/milestones` records an authorized manual milestone and appends it to the chronological event history. Admin and Dispatcher may update any container. A Transporter Operator may update only a container assigned to its transporter and cannot mark the container released.

Request:

```json
{
  "milestone": "IN_TRANSIT",
  "etaAt": "2026-12-31T10:00:00Z",
  "note": null
}
```

Supported milestones and transitions:

- `RELEASED`: Admin/Dispatcher only; valid from `AWAITING_RELEASE` or `AT_CFS`, changes status to `READY_FOR_PICKUP`.
- `IN_TRANSIT`: valid from `READY_FOR_PICKUP`; requires a future ETA and changes status to `IN_TRANSIT`.
- `DELAYED`: valid only from `IN_TRANSIT`; requires a non-blank note and a revised future ETA; status remains `IN_TRANSIT`.
- `DELIVERED`: valid only from `IN_TRANSIT`; changes status to `DELIVERED`.

The server records event/receipt times. ETA metadata includes `etaAt`, `etaUpdatedAt`, and `etaSource` (the actor's role); customer shipment responses expose these fields. Invalid transitions return `409 Conflict`; invalid or missing required fields return `400`; missing or out-of-scope containers return `404`.

## Operational email notifications

Only `RELEASED`, `DELAYED`, and `IN_TRANSIT` milestones create email notifications. A notification is queued only for enabled `CUSTOMER_READ_ONLY` accounts whose current demo `customerName` matches the shipment and whose email preference is enabled. No email is sent without opt-in.

SMTP delivery uses the provider-neutral SMTP adapter and is disabled by default. Configure `EMAIL_NOTIFICATIONS_ENABLED=true`, `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`, and `EMAIL_FROM` locally to enable delivery. Queued notifications remain visibly `PENDING` while delivery is disabled or not configured. Delivery attempts are retried up to the configured limit; terminal failures are visible to Admin and Dispatcher through `GET /admin/notification-deliveries`. If a customer opts out before a queued email is sent, that delivery is marked `CANCELLED`. SMS, WhatsApp, and public tracking links are not included in this slice.

## `GET /containers/{containerId}/matches`

Returns eligible available truck/driver recommendations for a pickup-ready container, ranked by an explainable score. Each recommended truck and driver must belong to the same transporter.

Only Admin and Dispatcher roles may request matching recommendations.

```json
[
  {
    "truckId": "TRK-21",
    "vehicleRegistration": "MH 04 AB 1234",
    "transporterName": "Coastal Haulage",
    "driverId": "DRV-71",
    "driverName": "Driver 71",
    "currentLocation": "JNPA",
    "distanceKm": 4.2,
    "equipmentType": "STANDARD",
    "availableFrom": "2026-12-30T09:00:00Z",
    "score": 94,
    "reasons": ["Equipment matches", "Available now", "Near pickup location"]
  }
]
```

Returns `404` when the container does not exist and `409` when it is not ready for pickup.

## `POST /assignments`

Confirms a dispatcher-selected recommendation. Assignment is not automatic.

Only Admin and Dispatcher roles may create assignments.

Request:

```json
{
  "containerId": "CTR-1001",
  "truckId": "TRK-21",
  "driverId": "DRV-71",
  "overrideReason": null
}
```

Response (`201 Created`):

```json
{
  "id": "ASN-5001",
  "containerId": "CTR-1001",
  "truckId": "TRK-21",
  "driverId": "DRV-71",
  "status": "CONFIRMED",
  "createdAt": "2026-12-30T08:15:00Z"
}
```

The backend rejects unavailable, cross-transporter, or equipment-incompatible choices and requires a non-blank `overrideReason` if the chosen truck/driver pair is not the top recommendation. The override reason is persisted with the assignment. Validation failures return `400`; conflicting state or availability returns `409`; missing entities return `404`.

## `GET /containers/{containerId}`

Returns the same container shape as `GET /containers`, or `404` when missing or outside the current user's scope. It is available to Admin, Dispatcher, and Transporter Operator roles.

## Gate windows and appointments

The pilot uses manually configured capacity windows; there is no port/CFS capacity integration. Each window is exactly 30 minutes. Times are ISO-8601 UTC instants. Windows are created by Admin or Dispatcher and cannot overlap for the same location and gate. A booking uses first-come, first-served capacity, enforced atomically by the backend.

### `GET /gate-windows` and `POST /gate-windows`

Admin, Dispatcher, and Transporter Operator may list future windows. Admin and Dispatcher may create a window.

Request:

```json
{
  "locationCode": "JNPA",
  "gateCode": "GATE-1",
  "startsAt": "2026-12-31T04:00:00Z",
  "endsAt": "2026-12-31T04:30:00Z",
  "capacity": 4
}
```

The response includes the configured capacity and current utilization:

```json
{
  "id": "GW-opaque-id",
  "locationCode": "JNPA",
  "gateCode": "GATE-1",
  "startsAt": "2026-12-31T04:00:00Z",
  "endsAt": "2026-12-31T04:30:00Z",
  "capacity": 4,
  "bookedCount": 1,
  "remainingCapacity": 3
}
```

Capacity must be positive and no greater than 200; start time must be in the future. Duplicate/overlapping windows return `409 Conflict`; invalid input returns `400`.

### `GET /appointments`, `POST /appointments`, and `DELETE /appointments/{appointmentId}`

Admin and Dispatcher can list all active appointments and book/cancel appointments for any confirmed assignment. A Transporter Operator can list and manage appointments only for confirmed assignments belonging to its transporter. Fleet Manager and Customer Read-only cannot access these routes.

Create request:

```json
{ "assignmentId": "ASN-5001", "gateWindowId": "GW-opaque-id" }
```

The response contains the assignment/container and gate-window details, `status: "BOOKED"`, and the booking actor/time. Creating a second active appointment for one assignment, booking a full window, or booking a past window returns `409 Conflict`. Missing or out-of-scope assignments/windows return `404`. Cancellation returns `204 No Content` and releases one capacity place; cancelled appointments are omitted from the active list.
