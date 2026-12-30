import { useEffect, useMemo, useState } from "react";
import type { FormEvent } from "react";
import { api } from "./api";
import ContainerPicker from "./ContainerPicker";
import { formatDateTime } from "./format";
import type { AppRole, Appointment, ContainerRecord, CreateGateWindowRequest, GateWindow } from "./types";

const windowLengthMinutes = 30;

function nextWindowStart(): string {
  const date = new Date();
  date.setSeconds(0, 0);
  date.setMinutes(Math.ceil((date.getMinutes() + 1) / windowLengthMinutes) * windowLengthMinutes);
  const localDate = new Date(date.getTime() - date.getTimezoneOffset() * 60_000);
  return localDate.toISOString().slice(0, 16);
}

function GateError({ message, onRetry }: { message: string; onRetry: () => void }) {
  return (
    <div className="notice notice-error" role="alert">
      <span>{message}</span>
      <button className="text-button" type="button" onClick={onRetry}>Try again</button>
    </div>
  );
}

export default function AppointmentScreen({
  role,
  reloadVersion,
}: {
  role: AppRole;
  reloadVersion: number;
}) {
  const canCreateWindows = role === "ADMIN" || role === "DISPATCHER";
  const [windows, setWindows] = useState<GateWindow[]>([]);
  const [appointments, setAppointments] = useState<Appointment[]>([]);
  const [selectedContainer, setSelectedContainer] = useState<ContainerRecord | null>(null);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [retryVersion, setRetryVersion] = useState(0);
  const [windowForm, setWindowForm] = useState({
    locationCode: "",
    gateCode: "",
    startsAt: nextWindowStart(),
    capacity: "1",
  });
  const [selectedWindowId, setSelectedWindowId] = useState("");
  const [savingWindow, setSavingWindow] = useState(false);
  const [booking, setBooking] = useState(false);
  const [cancellingId, setCancellingId] = useState<string | null>(null);
  const [windowError, setWindowError] = useState<string | null>(null);
  const [bookingError, setBookingError] = useState<string | null>(null);
  const [appointmentError, setAppointmentError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);

  useEffect(() => {
    const controller = new AbortController();
    setLoading(true);
    setLoadError(null);
    Promise.all([
      api.getGateWindows(controller.signal),
      api.getAppointments(controller.signal),
    ])
      .then(([availableWindows, activeAppointments]) => {
        setWindows(availableWindows);
        setAppointments(activeAppointments);
      })
      .catch((error: unknown) => {
        if (!controller.signal.aborted) {
          setWindows([]);
          setAppointments([]);
          setLoadError(error instanceof Error ? error.message : "Could not load gate appointments.");
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });
    return () => controller.abort();
  }, [reloadVersion, retryVersion]);

  const selectedWindow = windows.find((window) => window.id === selectedWindowId);
  const bookableWindows = useMemo(
    () => windows.filter((window) => window.remainingCapacity > 0),
    [windows],
  );
  const activeAssignmentIds = useMemo(
    () => new Set(appointments.map((appointment) => appointment.assignmentId)),
    [appointments],
  );
  const selectedContainerIsBookable = Boolean(
    selectedContainer?.assignmentId && !activeAssignmentIds.has(selectedContainer.assignmentId),
  );

  useEffect(() => {
    if (selectedContainer && !selectedContainerIsBookable) setSelectedContainer(null);
  }, [selectedContainer, selectedContainerIsBookable]);

  useEffect(() => {
    if (!bookableWindows.some((window) => window.id === selectedWindowId)) {
      setSelectedWindowId(bookableWindows[0]?.id ?? "");
    }
  }, [bookableWindows, selectedWindowId]);

  async function refreshAfterChange(message: string) {
    setSuccess(message);
    setWindowError(null);
    setBookingError(null);
    setAppointmentError(null);
    setSelectedContainer(null);
    setRetryVersion((version) => version + 1);
  }

  async function submitWindow(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!canCreateWindows || savingWindow) return;
    const startsAt = new Date(windowForm.startsAt);
    if (!Number.isFinite(startsAt.getTime()) || startsAt.getTime() <= Date.now()) {
      setWindowError("Choose a start time in the future.");
      return;
    }
    const payload: CreateGateWindowRequest = {
      locationCode: windowForm.locationCode.trim(),
      gateCode: windowForm.gateCode.trim(),
      startsAt: startsAt.toISOString(),
      endsAt: new Date(startsAt.getTime() + windowLengthMinutes * 60_000).toISOString(),
      capacity: Number(windowForm.capacity),
    };
    setSavingWindow(true);
    setWindowError(null);
    setSuccess(null);
    try {
      await api.createGateWindow(payload);
      setWindowForm((current) => ({ ...current, locationCode: "", gateCode: "", startsAt: nextWindowStart() }));
      await refreshAfterChange("Gate window created.");
    } catch (error) {
      setWindowError(error instanceof Error ? error.message : "Could not create the gate window.");
    } finally {
      setSavingWindow(false);
    }
  }

  async function submitBooking(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (booking || !selectedWindow || selectedWindow.remainingCapacity <= 0) return;
    if (!selectedContainer?.assignmentId || !selectedContainerIsBookable) {
      setBookingError("Choose an assigned container without an active appointment.");
      return;
    }
    setBooking(true);
    setBookingError(null);
    setSuccess(null);
    try {
      await api.createAppointment({
        assignmentId: selectedContainer.assignmentId,
        gateWindowId: selectedWindow.id,
      });
      await refreshAfterChange("Gate appointment booked.");
    } catch (error) {
      setBookingError(error instanceof Error ? error.message : "Could not book the gate appointment.");
    } finally {
      setBooking(false);
    }
  }

  async function cancelAppointment(appointmentId: string) {
    if (cancellingId) return;
    setCancellingId(appointmentId);
    setAppointmentError(null);
    setSuccess(null);
    try {
      await api.cancelAppointment(appointmentId);
      await refreshAfterChange("Gate appointment cancelled.");
    } catch (error) {
      setAppointmentError(error instanceof Error ? error.message : "Could not cancel the gate appointment.");
    } finally {
      setCancellingId(null);
    }
  }

  function retry() {
    setRetryVersion((version) => version + 1);
  }

  return (
    <div className="appointment-screen">
      <section className="page-heading">
        <div>
          <p className="eyebrow">GATE SCHEDULING</p>
          <h1>Gate appointments</h1>
          <p className="page-subtitle">Create capacity windows and schedule assigned containers.</p>
        </div>
      </section>

      {success && <div className="notice notice-success" role="status">{success}</div>}
      {loading ? (
        <div className="panel-message" role="status">Loading gate windows and appointments…</div>
      ) : loadError ? (
        <div className="panel-message"><GateError message={loadError} onRetry={retry} /></div>
      ) : (
        <>
          {canCreateWindows && (
            <section className="panel appointment-panel" aria-labelledby="create-window-title">
              <div className="panel-heading">
                <div><h2 id="create-window-title">Create a gate window</h2><p>Each window is 30 minutes long.</p></div>
              </div>
              <form className="appointment-form" onSubmit={(event) => void submitWindow(event)}>
                <label htmlFor="gate-location">Location code</label>
                <input id="gate-location" value={windowForm.locationCode} onChange={(event) => setWindowForm({ ...windowForm, locationCode: event.target.value })} required maxLength={32} />
                <label htmlFor="gate-code">Gate code</label>
                <input id="gate-code" value={windowForm.gateCode} onChange={(event) => setWindowForm({ ...windowForm, gateCode: event.target.value })} required maxLength={32} />
                <label htmlFor="gate-starts-at">Start time</label>
                <input id="gate-starts-at" type="datetime-local" min={nextWindowStart()} value={windowForm.startsAt} onChange={(event) => setWindowForm({ ...windowForm, startsAt: event.target.value })} required />
                <p className="appointment-hint">Ends 30 minutes after the selected start: {windowForm.startsAt ? formatDateTime(new Date(new Date(windowForm.startsAt).getTime() + windowLengthMinutes * 60_000).toISOString()) : "Select a start time"}.</p>
                <label htmlFor="gate-capacity">Capacity</label>
                <input id="gate-capacity" type="number" min="1" max="200" step="1" value={windowForm.capacity} onChange={(event) => setWindowForm({ ...windowForm, capacity: event.target.value })} required />
                {windowError && <div className="notice notice-error" role="alert">{windowError}</div>}
                <button className="button button-primary" type="submit" disabled={savingWindow}>
                  {savingWindow ? "Creating window…" : "Create window"}
                </button>
              </form>
            </section>
          )}

          <section className="panel appointment-panel" aria-labelledby="book-appointment-title">
            <div className="panel-heading">
              <div><h2 id="book-appointment-title">Book an appointment</h2>              <p>Only assigned containers without an active appointment can be scheduled.</p></div>
            </div>
            <form className="appointment-form appointment-booking-form" onSubmit={(event) => void submitBooking(event)}>
              <label htmlFor="appointment-container">Assigned container</label>
              <ContainerPicker
                id="appointment-container"
                label="Assigned container"
                selected={selectedContainer}
                onSelect={setSelectedContainer}
                reloadVersion={reloadVersion + retryVersion}
                assignedOnly
                excludedAssignmentIds={activeAssignmentIds}
              />
              <label htmlFor="appointment-window">Gate window</label>
              <select id="appointment-window" value={selectedWindowId} onChange={(event) => setSelectedWindowId(event.target.value)} required disabled={windows.length === 0}>
                {windows.length === 0 ? <option value="">No gate windows available</option> : windows.map((window) => (
                  <option key={window.id} value={window.id} disabled={window.remainingCapacity <= 0}>
                    {window.locationCode} · {window.gateCode} · {formatDateTime(window.startsAt)} · {window.bookedCount}/{window.capacity} booked · {window.remainingCapacity} spaces left
                  </option>
                ))}
              </select>
              {selectedWindow && <p className="appointment-capacity" aria-live="polite">
                Capacity: {selectedWindow.bookedCount} of {selectedWindow.capacity} booked · {selectedWindow.remainingCapacity} remaining
              </p>}
              <p className="appointment-hint">Search or browse assigned containers; containers with active appointments are excluded.</p>
              {windows.length > 0 && bookableWindows.length === 0 && <p className="appointment-hint">All available gate windows are full.</p>}
              {bookingError && <div className="notice notice-error" role="alert">{bookingError}</div>}
              <button className="button button-primary" type="submit" disabled={booking || !selectedContainerIsBookable || !selectedWindow || selectedWindow.remainingCapacity <= 0}>
                {booking ? "Booking…" : "Book appointment"}
              </button>
            </form>
          </section>

          <section className="panel appointment-panel" aria-labelledby="active-appointments-title">
            <div className="panel-heading">
              <div><h2 id="active-appointments-title">Active appointments</h2><p>Booked gate slots for assigned containers.</p></div>
              <span className="count-badge">{appointments.length} {appointments.length === 1 ? "appointment" : "appointments"}</span>
            </div>
            {appointmentError && <div className="appointment-list-error"><div className="notice notice-error" role="alert">{appointmentError}</div></div>}
            {appointments.length === 0 ? (
              <div className="panel-message">No active appointments.</div>
            ) : (
              <div className="appointment-list">
                {appointments.map((appointment) => (
                  <article className="appointment-record" key={appointment.id}>
                    <div className="appointment-record-main">
                      <strong>{appointment.containerNumber}</strong>
                      <span>{appointment.locationCode} · {appointment.gateCode}</span>
                      <span>{formatDateTime(appointment.startsAt)} – {formatDateTime(appointment.endsAt)}</span>
                      <span>{appointment.transporterName} · {appointment.status}</span>
                    </div>
                    <button className="button button-secondary" type="button" onClick={() => void cancelAppointment(appointment.id)} disabled={cancellingId !== null}>
                      {cancellingId === appointment.id ? "Cancelling…" : "Cancel"}
                    </button>
                  </article>
                ))}
              </div>
            )}
          </section>
        </>
      )}
    </div>
  );
}
