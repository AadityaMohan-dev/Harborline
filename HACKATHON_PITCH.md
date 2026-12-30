# Harborline Hackathon Pitch

## Suggested 5-slide outline

### 1. The coordination gap

Container moves involve shippers, transporters, drivers, ports, CFSs, and
customers. When status and dispatch live in separate calls, chats, and
spreadsheets, teams can lose time coordinating and customers lack a dependable
shared update.

**Visual:** a simple handoff diagram showing the separate parties and scattered
status sources. Label it as the current workflow/problem, not measured research
data.

### 2. The Harborline idea

One operations workspace for container visibility and trucking decisions:

- Searchable container status and history.
- Explainable truck/driver recommendations.
- Dispatcher-confirmed assignments.
- Gate appointments, milestones, ETA, and scoped customer status.

### 3. How the workflow works

**Status update → pickup-ready container → recommended truck/driver →
dispatcher approval → gate appointment → milestone and ETA → customer view**

Emphasize that the dispatcher stays in control and the system records the
decision.

### 4. Live prototype

Walk through the prepared flow in [HACKATHON_DEMO.md](./HACKATHON_DEMO.md):
choose a ready container, review recommendations, confirm an assignment, book
a configured gate window, and show a shipment milestone/customer view.

### 5. What comes next

The pilot should measure dwell time, gate waiting, detention/demurrage,
transporter adoption, and ETA accuracy against agreed baselines. Future work
includes real partner connectors, trusted GPS/telematics, mobile driver updates,
actual gate-system integration, and stronger production identity/security.

**Be transparent:** the current prototype uses synthetic data and simulated
integrations. It does not yet prove reductions in cost, dwell, or waiting.

## 60–90 second speaker draft

“A container move can cross several organizations, but the status and dispatch
decisions are often spread across calls, messages, and spreadsheets. That makes
it hard to know what is ready, which truck can take it, whether a gate slot is
available, and what ETA to give a customer.

Harborline brings those decisions into one operations workflow. The dispatcher
can review container status, compare truck and driver recommendations, approve
an assignment, coordinate a gate appointment, and record shipment milestones.
Customers can see a scoped status and ETA without calling the dispatcher.

The key design choice is human control: Harborline recommends a match, but the
dispatcher confirms it. We built this as a working prototype with role-based
access, searchable container lists, and persisted operational workflows.

Today’s data and integration feeds are synthetic; this is not live GPS or a
port partnership. Our next step is a measured pilot with real partner data,
baseline metrics, and agreed definitions for dwell, gate waiting, and ETA
accuracy. Harborline is intended to help teams coordinate and use existing
capacity better—not to claim software can remove road congestion or create
drivers.”

## Questions to prepare for

**Is this connected to real ports, CFSs, or an ERP?**  
No. The current integration profiles simulate normalized events. A real
connector needs a partner API contract, sample payloads, and approved
authentication.

**Does it track trucks live?**  
No. The prototype records status events and ETA updates; trusted GPS or
telematics is future work.

**Does the matching automatically dispatch a truck?**  
No. It ranks eligible options. A dispatcher confirms the assignment and must
explain a non-top-ranked choice.

**Have dwell time or costs already fallen?**  
We have not established that. The prototype needs real source data, baseline
periods, and agreed KPI definitions before outcomes can be measured.

**What is needed for a real pilot?**  
A willing operator and transporter group, sample operational data, partner
integration documentation, gate-time data, security review, and a jointly
defined measurement plan.

