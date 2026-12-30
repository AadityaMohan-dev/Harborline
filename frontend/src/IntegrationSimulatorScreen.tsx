import { useState } from "react";
import type { FormEvent } from "react";
import { api } from "./api";
import ContainerPicker from "./ContainerPicker";
import { formatStatus } from "./format";
import type {
  ContainerRecord,
  ContainerStatus,
  IntegrationSource,
  LocationType,
  MockStatusEventResponse,
} from "./types";
import { containerStatuses } from "./types";

const sourceProfiles: Array<{
  source: IntegrationSource;
  name: string;
  description: string;
  locationCode: string;
  locationName: string;
  locationType: LocationType;
}> = [
  {
    source: "ERP",
    name: "Demo ERP",
    description: "Shipment and order status feed",
    locationCode: "ERP-01",
    locationName: "Demo ERP",
    locationType: "PORT",
  },
  {
    source: "PORT",
    name: "Demo Port Terminal",
    description: "Terminal and gate status feed",
    locationCode: "JNPA",
    locationName: "JNPA Terminal",
    locationType: "PORT",
  },
  {
    source: "CFS",
    name: "Demo CFS",
    description: "Container freight station status feed",
    locationCode: "CFS-MUM",
    locationName: "Mumbai CFS",
    locationType: "CFS",
  },
  {
    source: "ICD",
    name: "Demo ICD / Yard",
    description: "Inland depot and empty yard status feed",
    locationCode: "ICD-TLG",
    locationName: "Talegaon ICD",
    locationType: "ICD",
  },
];

function localDateTimeValue(date: Date): string {
  return new Date(date.getTime() - date.getTimezoneOffset() * 60_000).toISOString().slice(0, 16);
}

function createEventId(source: IntegrationSource): string {
  return `demo-${source.toLowerCase()}-${Date.now()}`;
}

function resultMessage(result: MockStatusEventResponse): string {
  if (result.duplicate) return "Duplicate recognized. The existing event was returned without adding another history entry.";
  if (result.currentStateUpdated) return "Demo event saved and current container status updated.";
  return "Demo event saved to history. The newer current status was preserved.";
}

export default function IntegrationSimulatorScreen({ reloadVersion }: { reloadVersion: number }) {
  const [source, setSource] = useState<IntegrationSource>("CFS");
  const [selectedContainer, setSelectedContainer] = useState<ContainerRecord | null>(null);
  const [status, setStatus] = useState<ContainerStatus>("READY_FOR_PICKUP");
  const [locationCode, setLocationCode] = useState("CFS-MUM");
  const [locationName, setLocationName] = useState("Mumbai CFS");
  const [locationType, setLocationType] = useState<LocationType>("CFS");
  const [sourceEventId, setSourceEventId] = useState(() => createEventId("CFS"));
  const [occurredAt, setOccurredAt] = useState(() => localDateTimeValue(new Date()));
  const [saving, setSaving] = useState(false);
  const [submitError, setSubmitError] = useState<string | null>(null);
  const [result, setResult] = useState<MockStatusEventResponse | null>(null);

  function chooseSource(nextSource: IntegrationSource) {
    const profile = sourceProfiles.find((item) => item.source === nextSource);
    if (!profile) return;
    setSource(nextSource);
    setLocationCode(profile.locationCode);
    setLocationName(profile.locationName);
    setLocationType(profile.locationType);
    setSourceEventId(createEventId(nextSource));
    setSubmitError(null);
    setResult(null);
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSubmitError(null);
    setResult(null);
    const eventTime = new Date(occurredAt);
    if (!selectedContainer) {
      setSubmitError("Choose a container from the loaded demo records.");
      return;
    }
    if (!sourceEventId.trim() || !locationCode.trim() || !locationName.trim()) {
      setSubmitError("Enter a source event ID, location code, and location name.");
      return;
    }
    if (!Number.isFinite(eventTime.getTime())) {
      setSubmitError("Enter a valid event date and time.");
      return;
    }

    setSaving(true);
    try {
      const response = await api.ingestMockStatusEvent({
        sourceSystem: source,
        sourceEventId: sourceEventId.trim(),
        containerNumber: selectedContainer.containerNumber,
        status,
        locationCode: locationCode.trim(),
        locationName: locationName.trim(),
        locationType,
        occurredAt: eventTime.toISOString(),
      });
      setResult(response);
    } catch (failure) {
      setSubmitError(failure instanceof Error ? failure.message : "Could not submit the demo event.");
    } finally {
      setSaving(false);
    }
  }

  return (
    <section className="integration-screen">
      <header className="page-heading">
        <div>
          <p className="eyebrow">SIMULATED SOURCE FEEDS</p>
          <h1>Demo integrations</h1>
          <p className="page-subtitle">Exercise the normalized status feed without partner credentials or external connections.</p>
        </div>
      </header>

      <div className="notice integration-demo-notice" role="note">
        These are simulator profiles, not real partnerships. Events use synthetic demo records and are submitted to this app's mock endpoint.
      </div>

      <section className="integration-profile-grid" aria-label="Demo source profiles">
        {sourceProfiles.map((profile) => (
          <article className={`integration-profile ${source === profile.source ? "integration-profile-active" : ""}`} key={profile.source}>
            <div className="integration-profile-heading">
              <span className="integration-profile-icon" aria-hidden="true">{profile.source.slice(0, 1)}</span>
              <span className="integration-demo-badge">SIMULATOR</span>
            </div>
            <strong>{profile.name}</strong>
            <span>{profile.description}</span>
          </article>
        ))}
      </section>

      <section className="panel integration-panel" aria-labelledby="integration-form-title">
        <div className="panel-heading">
          <div>
            <h2 id="integration-form-title">Send a demo status event</h2>
            <p>Repeat the same source event ID to demonstrate idempotency.</p>
          </div>
        </div>

        <form className="integration-form" onSubmit={(event) => void submit(event)} noValidate>
            <label htmlFor="integration-source">Demo source</label>
            <select id="integration-source" value={source} onChange={(event) => chooseSource(event.target.value as IntegrationSource)}>
              {sourceProfiles.map((profile) => <option key={profile.source} value={profile.source}>{profile.name}</option>)}
            </select>

            <label htmlFor="integration-container">Container</label>
            <ContainerPicker
              id="integration-container"
              label="Container"
              selected={selectedContainer}
              onSelect={setSelectedContainer}
              reloadVersion={reloadVersion}
            />

            <label htmlFor="integration-status">Normalized status</label>
            <select id="integration-status" value={status} onChange={(event) => setStatus(event.target.value as ContainerStatus)}>
              {containerStatuses.map((value) => <option key={value} value={value}>{formatStatus(value)}</option>)}
            </select>

            <label htmlFor="integration-location-type">Location type</label>
            <select id="integration-location-type" value={locationType} onChange={(event) => setLocationType(event.target.value as LocationType)}>
              <option value="PORT">Port</option>
              <option value="CFS">CFS</option>
              <option value="ICD">ICD</option>
              <option value="EMPTY_YARD">Empty yard</option>
            </select>

            <label htmlFor="integration-location-code">Location code</label>
            <input id="integration-location-code" value={locationCode} onChange={(event) => setLocationCode(event.target.value)} maxLength={32} required />

            <label htmlFor="integration-location-name">Location name</label>
            <input id="integration-location-name" value={locationName} onChange={(event) => setLocationName(event.target.value)} maxLength={128} required />

            <label htmlFor="integration-event-id">Source event ID</label>
            <input id="integration-event-id" value={sourceEventId} onChange={(event) => setSourceEventId(event.target.value)} maxLength={128} required />

            <label htmlFor="integration-occurred-at">Event occurred at</label>
            <input id="integration-occurred-at" type="datetime-local" value={occurredAt} onChange={(event) => setOccurredAt(event.target.value)} required />

            {submitError && <div className="notice notice-error" role="alert">{submitError}</div>}
            {result && (
              <div className="integration-result notice notice-success" role="status">
                <strong>{resultMessage(result)}</strong>
                <span>Event {result.event.id} · {formatStatus(result.event.status)} · {result.event.location.name}</span>
              </div>
            )}
            <button className="button button-primary" type="submit" disabled={saving || !selectedContainer}>
              {saving ? "Sending demo event…" : "Send demo event"}
            </button>
        </form>
      </section>
    </section>
  );
}
