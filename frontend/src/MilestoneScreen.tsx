import { useEffect, useState } from "react";
import type { FormEvent } from "react";
import { api } from "./api";
import ContainerPicker from "./ContainerPicker";
import { formatDateTime, formatStatus } from "./format";
import type { AppRole, ContainerRecord, Milestone, NotificationDelivery } from "./types";

const milestoneLabels: Record<Milestone, string> = {
  RELEASED: "Released",
  DELAYED: "Delayed",
  IN_TRANSIT: "In transit",
  DELIVERED: "Delivered",
};

function availableMilestones(status: ContainerRecord["status"], role: AppRole): Milestone[] {
  if ((status === "AWAITING_RELEASE" || status === "AT_CFS") && role !== "TRANSPORTER_OPERATOR") return ["RELEASED"];
  if (status === "READY_FOR_PICKUP") return ["IN_TRANSIT"];
  if (status === "IN_TRANSIT") return ["DELAYED", "DELIVERED"];
  return [];
}

function MilestoneScreen({ role, reloadVersion }: { role: AppRole; reloadVersion: number }) {
  const canUpdate = role === "ADMIN" || role === "DISPATCHER" || role === "TRANSPORTER_OPERATOR";
  const canViewDeliveries = role === "ADMIN" || role === "DISPATCHER";
  const [deliveries, setDeliveries] = useState<NotificationDelivery[]>([]);
  const [deliveryError, setDeliveryError] = useState<string | null>(null);
  const [selectedContainer, setSelectedContainer] = useState<ContainerRecord | null>(null);
  const [milestone, setMilestone] = useState<Milestone | "">("");
  const [etaAt, setEtaAt] = useState("");
  const [note, setNote] = useState("");
  const [saving, setSaving] = useState(false);
  const [submitError, setSubmitError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);
  const [retryVersion, setRetryVersion] = useState(0);

  useEffect(() => {
    if (!canViewDeliveries) {
      setDeliveries([]);
      setDeliveryError(null);
      return;
    }
    const controller = new AbortController();
    setDeliveryError(null);
    api.getNotificationDeliveries(controller.signal)
      .then(setDeliveries)
      .catch((error: unknown) => {
        if (!controller.signal.aborted) {
          setDeliveries([]);
          setDeliveryError(error instanceof Error ? error.message : "Could not load notification delivery status.");
        }
      });
    return () => controller.abort();
  }, [canViewDeliveries, reloadVersion, retryVersion]);

  const choices = selectedContainer ? availableMilestones(selectedContainer.status, role) : [];
  const needsEta = milestone === "IN_TRANSIT" || milestone === "DELAYED";
  const needsNote = milestone === "DELAYED";
  const etaIsFuture = Boolean(etaAt) && Date.parse(etaAt) > Date.now();

  function chooseContainer(container: ContainerRecord | null) {
    setSelectedContainer(container);
    const available = container ? availableMilestones(container.status, role) : [];
    setMilestone(available[0] ?? "");
    setEtaAt("");
    setSubmitError(null);
    setSuccess(null);
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSubmitError(null);
    setSuccess(null);
    if (!selectedContainer || !milestone || !choices.includes(milestone)) {
      setSubmitError("Choose a container and a milestone valid for its current status.");
      return;
    }
    if (needsEta && !etaIsFuture) {
      setSubmitError("Estimated arrival must be a future date and time.");
      return;
    }
    if (needsNote && !note.trim()) {
      setSubmitError("Add a note explaining the delay.");
      return;
    }

    setSaving(true);
    try {
      await api.createContainerMilestone(selectedContainer.id, {
        milestone,
        ...(milestone === "RELEASED" ? { etaAt: etaAt ? new Date(etaAt).toISOString() : null } : {}),
        ...(needsEta ? { etaAt: new Date(etaAt).toISOString() } : {}),
        ...(needsNote ? { note: note.trim() } : {}),
      });
      setSuccess(`${milestoneLabels[milestone]} recorded for ${selectedContainer.containerNumber}.`);
      setSelectedContainer(null);
      setMilestone("");
      setEtaAt("");
      setNote("");
      setRetryVersion((version) => version + 1);
    } catch (error) {
      setSubmitError(error instanceof Error ? error.message : "The milestone could not be recorded.");
    } finally {
      setSaving(false);
    }
  }

  if (!canUpdate) {
    return <div className="notice notice-error" role="alert">Your role cannot update container milestones.</div>;
  }

  return (
    <section className="milestone-screen">
      <header className="page-heading">
        <div>
          <p className="eyebrow">MANUAL STATUS UPDATES</p>
          <h1>Container milestones</h1>
          <p className="page-subtitle">Record release, transit, delivery, or an authorized delay with a manually entered ETA.</p>
        </div>
      </header>

      <section className="panel milestone-panel" aria-labelledby="milestone-form-title">
        <div className="panel-heading">
          <div>
            <h2 id="milestone-form-title">Record a milestone</h2>
            <p>Choices are limited to transitions allowed from the current status.</p>
          </div>
        </div>
        <form className="milestone-form" onSubmit={(event) => void submit(event)} noValidate>
            <label htmlFor="milestone-container">Container</label>
            <ContainerPicker
              id="milestone-container"
              label="Container"
              selected={selectedContainer}
              onSelect={chooseContainer}
              reloadVersion={reloadVersion + retryVersion}
              assignedOnly={role === "TRANSPORTER_OPERATOR"}
            />

            <label htmlFor="milestone-choice">Milestone</label>
            <select
              id="milestone-choice"
              value={milestone}
              onChange={(event) => { setMilestone(event.target.value as Milestone | ""); setSubmitError(null); }}
              disabled={!choices.length}
              required
            >
              <option value="">No valid milestone available</option>
              {choices.map((choice) => <option key={choice} value={choice}>{milestoneLabels[choice]}</option>)}
            </select>
            {selectedContainer && choices.length === 0 && (
              <p className="field-hint">No milestone transition is available for {formatStatus(selectedContainer.status)}.</p>
            )}

            {milestone === "RELEASED" && (
              <>
                <label htmlFor="milestone-release-eta">Estimated arrival (optional)</label>
                <input id="milestone-release-eta" type="datetime-local" value={etaAt} onChange={(event) => setEtaAt(event.target.value)} />
              </>
            )}
            {needsEta && (
              <>
                <label htmlFor="milestone-eta">Estimated arrival</label>
                <input
                  id="milestone-eta"
                  type="datetime-local"
                  value={etaAt}
                  onChange={(event) => { setEtaAt(event.target.value); setSubmitError(null); }}
                  aria-invalid={Boolean(etaAt) && !etaIsFuture}
                  required
                />
                <p className="field-hint">Enter a future date and time. ETA is recorded manually.</p>
              </>
            )}
            {needsNote && (
              <>
                <label htmlFor="milestone-note">Delay reason</label>
                <textarea id="milestone-note" value={note} onChange={(event) => { setNote(event.target.value); setSubmitError(null); }} rows={3} required />
              </>
            )}
            {submitError && <div className="notice notice-error" role="alert">{submitError}</div>}
            {success && <div className="notice notice-success" role="status">{success}</div>}
            <button className="button button-primary" type="submit" disabled={saving || !milestone || !choices.length}>
              {saving ? "Recording…" : "Record milestone"}
            </button>
        </form>
      </section>

      {canViewDeliveries && (
        <section className="panel delivery-panel" aria-labelledby="delivery-title">
          <div className="panel-heading">
            <div>
              <h2 id="delivery-title">Email notification deliveries</h2>
              <p>Customer email alerts are sent only when the customer has opted in.</p>
            </div>
          </div>
          {deliveryError ? (
            <div className="milestone-form">
              <div className="notice notice-error" role="alert">{deliveryError}</div>
              <button className="button button-secondary" type="button" onClick={() => setRetryVersion((version) => version + 1)}>Try again</button>
            </div>
          ) : deliveries.length === 0 ? (
            <div className="panel-message">No email notification deliveries are queued or recorded.</div>
          ) : (
            <div className="table-scroll">
              <table className="delivery-table">
                <thead><tr>
                  <th scope="col">Container</th><th scope="col">Milestone</th><th scope="col">Delivery state</th>
                  <th scope="col">Attempts</th><th scope="col">Created</th><th scope="col">Next attempt / sent</th><th scope="col">Details</th>
                </tr></thead>
                <tbody>
                  {deliveries.map((delivery) => (
                    <tr key={delivery.id}>
                      <td><strong>{delivery.containerNumber}</strong></td>
                      <td>{milestoneLabels[delivery.milestone]}</td>
                      <td><strong className={`delivery-state delivery-state-${delivery.status.toLowerCase()}`}>{delivery.status}</strong></td>
                      <td>{delivery.attempts}</td>
                      <td>{formatDateTime(delivery.createdAt)}</td>
                      <td>{delivery.sentAt ? `Sent ${formatDateTime(delivery.sentAt)}` : `Next ${formatDateTime(delivery.nextAttemptAt)}`}</td>
                      <td>{delivery.lastError || "—"}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>
      )}
    </section>
  );
}

export default MilestoneScreen;
