# Harborline Project Overview

## Why we are building this

Container transport depends on coordination between shippers, transporters, drivers, ports, CFSs, ICDs, and customers. In a fragmented operation, that coordination often happens through phone calls, messaging apps, and spreadsheets. Dispatchers may not have one reliable view of container readiness, truck availability, gate appointments, or the latest ETA.

That fragmented view can contribute to avoidable waiting, long dwell times, detention and demurrage costs, underused trucks, and customers calling for updates. Harborline is intended to give the operations team one shared workspace for container status and trucking decisions, so it can make better use of the trucks and containers already available.

Software cannot remove road congestion, create parking, or resolve a shortage of drivers. The goal is to improve visibility, coordination, and use of existing capacity.

## The problems the MVP addresses

- **Scattered container status:** Bring container status, location, source, update time, dwell, and ETA into a searchable operations view.
- **Fragmented fleet operations:** Onboard transporters, vehicles, and drivers in one place and record availability and equipment details.
- **Manual dispatch:** Recommend eligible truck-and-driver combinations for pickup-ready containers, with reasons that help dispatchers review the choices.
- **Uncontrolled assignment:** Require an explicit dispatcher confirmation; record a reason when the dispatcher chooses a non-top recommendation.
- **Uncoordinated gate booking:** Let users book available capacity windows for assigned jobs and prevent duplicate or over-capacity bookings within Harborline.
- **Limited customer updates:** Show scoped shipment status and ETA to customer accounts and support opt-in email notifications for milestones.
- **Little operational reporting:** Summarize recorded status, reported dwell, transit, and assignment activity while identifying metrics that cannot yet be calculated from available data.

## How it works

Harborline is a web application with a React and TypeScript frontend, a Java/Spring Boot REST API, and PostgreSQL persistence. The API enforces authenticated roles and scopes: Admins and Dispatchers have operational access, Fleet Managers manage fleet records, Transporter Operators see their own fleet and assigned jobs, and Customer Read-only accounts see only their scoped shipment status and ETA.

The operations board requests filtered container pages from the backend rather than downloading the whole dataset. Other container selectors use the same server-side search and pagination. Summary counts are calculated in the database. State-changing actions are validated by the backend, and dispatch assignment and gate capacity are protected against conflicting operations.

Container updates are retained as source-attributed events. A normalized status event can update the current container view when it is newer than the existing status; duplicate source event IDs are recognized, and older events do not replace newer status. The matching service presents recommendations, not automatic dispatch. A dispatcher remains responsible for confirming the assignment.

## Typical operating flow

1. **Record or receive a status update.** An operator records a milestone, or an Admin/Dispatcher sends a normalized event through the demo integration screen.
2. **Review readiness.** The operations board filters and searches containers, shows their current status and source freshness, and identifies containers ready for pickup.
3. **Review truck and driver recommendations.** The dispatcher opens a ready container and compares eligible options and their fit.
4. **Confirm dispatch.** The dispatcher confirms an assignment. A non-top recommendation requires an override reason.
5. **Book gate capacity.** An authorized user books an available gate window for the assigned job. Harborline rejects duplicate bookings and reservations beyond the configured window capacity.
6. **Update transit and ETA.** An authorized user records allowed milestones and a manual ETA when applicable. Status history remains available for review.
7. **Keep the customer informed.** A Customer Read-only account can view its scoped shipment status and ETA. Email is queued only when the customer has opted in and notification delivery is configured.
8. **Review recorded activity.** Admins and Dispatchers use reports to review available operational measures and data limitations.

## What is currently a demo limitation

- Seeded containers, fleet, and status history are synthetic; the timeline is not live GPS tracking.
- ERP, port, CFS, and ICD/yard profiles are simulators. There are no live partner connections, and no partnership is implied.
- Gate windows are manually configured; they are not synchronized with port or CFS slot systems.
- Seeded dwell values are illustrative. Detention cost, gate waiting time, transporter on-time rate, and ETA accuracy need reliable source data and agreed definitions before they can be reported.
- Customer and transporter data scope uses MVP assumptions that should be reviewed before loading real company data.
- Email notifications use SMTP configuration and are disabled by default. SMS, WhatsApp, and public shareable tracking links are not included.

## What we can add in the future

### Integrations and live visibility

- Connect selected ERP, port, CFS, and ICD systems through documented, authenticated adapters.
- Map partner-specific status codes to Harborline's normalized status model; add retries, reconciliation, integration health, and a visible exception queue.
- Add trusted GPS or telematics feeds for truck location and more accurate ETAs.
- Integrate actual gate-slot availability and capture arrival, entry, and exit times.

### Driver and customer experience

- Build a mobile-friendly driver workflow for accepting jobs, reporting pickup/delivery milestones, and sharing location with consent.
- Add secure, expiring customer tracking links and configurable SMS/WhatsApp notifications.
- Support customer-specific delivery commitments and ETA change notifications.

### Better measurement and operations

- Define pilot baselines and targets for container dwell, gate waiting, detention/demurrage, transporter adoption, truck turnaround, and ETA accuracy.
- Capture charge rules, free time, gate timestamps, and delivery commitments so reports use auditable inputs rather than estimates.
- Add date-range reports, transporter scorecards, exception alerts, and capacity utilization analysis.
- Evaluate matching quality against dispatcher decisions and pilot outcomes before considering any automated dispatch.

### Production readiness

- Replace name-based customer scope with stable organization IDs and formal tenant boundaries.
- Add organization SSO, documented password recovery, audit retention, monitoring, backups, rate limits, and deployment secrets management.
- Review data retention, consent, availability targets, operational support, and failure procedures with the pilot partners.

## Measuring success

Before a pilot, record baseline values and agree how each metric is calculated. Then compare:

- Container dwell time.
- Truck waiting and turnaround time at gates.
- Detention and demurrage charges.
- Transporter onboarding and active platform usage.
- ETA accuracy and customer support calls for status.

The MVP provides workflows and some underlying records for measurement, but it does not yet have all the real-world inputs needed to claim that these outcomes have improved.
