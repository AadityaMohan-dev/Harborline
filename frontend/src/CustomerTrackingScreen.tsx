import { useEffect, useState } from "react";
import { api } from "./api";
import { formatDateTime, formatStatus, freshnessLabel, getFreshness } from "./format";
import type { AuthUser, CustomerShipment } from "./types";

export default function CustomerTrackingScreen({
  user,
  onLogout,
  logoutError,
}: {
  user: AuthUser;
  onLogout: () => void;
  logoutError?: string | null;
}) {
  const [shipments, setShipments] = useState<CustomerShipment[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [emailEnabled, setEmailEnabled] = useState(false);
  const [preferencesLoading, setPreferencesLoading] = useState(true);
  const [preferencesLoaded, setPreferencesLoaded] = useState(false);
  const [preferencesSaving, setPreferencesSaving] = useState(false);
  const [preferencesError, setPreferencesError] = useState<string | null>(null);
  const [preferencesSuccess, setPreferencesSuccess] = useState<string | null>(null);
  const [preferencesRetry, setPreferencesRetry] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    api.getCustomerShipments(controller.signal)
      .then(setShipments)
      .catch((requestError: unknown) => {
        if (!controller.signal.aborted) {
          setError(requestError instanceof Error ? requestError.message : "Could not load shipment tracking.");
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });
    return () => controller.abort();
  }, []);

  useEffect(() => {
    const controller = new AbortController();
    setPreferencesLoading(true);
    setPreferencesError(null);
    api.getCustomerNotificationPreferences(controller.signal)
      .then((preferences) => {
        setEmailEnabled(preferences.emailEnabled);
        setPreferencesLoaded(true);
      })
      .catch((requestError: unknown) => {
        if (!controller.signal.aborted) {
          setPreferencesError(requestError instanceof Error ? requestError.message : "Could not load email notification preferences.");
          setPreferencesLoaded(false);
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setPreferencesLoading(false);
      });
    return () => controller.abort();
  }, [preferencesRetry]);

  async function updateEmailPreference(enabled: boolean) {
    setPreferencesSaving(true);
    setPreferencesError(null);
    setPreferencesSuccess(null);
    try {
      const saved = await api.updateCustomerNotificationPreferences({ emailEnabled: enabled });
      setEmailEnabled(saved.emailEnabled);
      setPreferencesSuccess(saved.emailEnabled
        ? "Email notifications are enabled."
        : "Email notifications are turned off.");
    } catch (requestError) {
      setPreferencesError(requestError instanceof Error ? requestError.message : "Could not save your email notification preference.");
    } finally {
      setPreferencesSaving(false);
    }
  }

  return (
    <main className="tracking-page">
      <header className="tracking-header">
        <div className="auth-brand">harborline<small>SHIPMENT TRACKING</small></div>
        <div className="tracking-account">
          <span>{user.email}</span>
          <button className="button button-secondary" type="button" onClick={onLogout}>Sign out</button>
        </div>
      </header>
      <section className="tracking-content">
        {logoutError && <div className="notice notice-error" role="alert">{logoutError}</div>}
        <p className="eyebrow">CUSTOMER TRACKING</p>
        <h1>Your shipments</h1>
        <p className="page-subtitle">Current status and estimated arrival for shipments linked to your company.</p>
        <section className="panel notification-preferences" aria-labelledby="notification-preferences-title">
          <div>
            <h2 id="notification-preferences-title">Email notifications</h2>
            <p>Receive shipment milestone updates by email. This is optional and off until you opt in.</p>
          </div>
          {preferencesLoading ? (
            <span className="small-empty" role="status">Loading preference…</span>
          ) : preferencesError && !preferencesLoaded ? (
            <div className="preference-error">
              <div className="notice notice-error" role="alert">{preferencesError}</div>
              <button className="button button-secondary" type="button" onClick={() => setPreferencesRetry((version) => version + 1)}>Try again</button>
            </div>
          ) : (
            <label className="email-opt-in">
              <input
                type="checkbox"
                checked={emailEnabled}
                disabled={preferencesSaving}
                onChange={(event) => void updateEmailPreference(event.target.checked)}
              />
              <span>Send me shipment milestone emails</span>
            </label>
          )}
          {preferencesError && preferencesLoaded && <div className="notice notice-error" role="alert">{preferencesError}</div>}
          {preferencesSuccess && <div className="notice notice-success" role="status">{preferencesSuccess}</div>}
          {preferencesSaving && <span className="small-empty" role="status">Saving preference…</span>}
        </section>
        {error && <div className="notice notice-error" role="alert">{error}</div>}
        {loading ? (
          <div className="small-empty" role="status">Loading shipment status…</div>
        ) : error ? null : shipments.length === 0 ? (
          <div className="empty-state"><strong>No shipments are linked to your account.</strong></div>
        ) : (
          <div className="panel tracking-table-wrap">
            <table className="tracking-table">
              <thead>
                <tr>
                  <th scope="col">Container</th>
                  <th scope="col">Shipment reference</th>
                  <th scope="col">Status</th>
                  <th scope="col">Estimated arrival</th>
                  <th scope="col">ETA source and freshness</th>
                </tr>
              </thead>
              <tbody>
                {shipments.map((shipment) => (
                  <tr key={shipment.shipmentReference}>
                    <td><strong>{shipment.containerNumber}</strong></td>
                    <td>{shipment.shipmentReference}</td>
                    <td>{formatStatus(shipment.status)}</td>
                    <td>{formatDateTime(shipment.etaAt)}</td>
                    <td>
                      {shipment.etaUpdatedAt ? (
                        <div className="customer-eta-meta">
                          <span className={`freshness freshness-${getFreshness(shipment.etaUpdatedAt)}`}>
                            <span className="freshness-dot" aria-hidden="true" />
                            {freshnessLabel(getFreshness(shipment.etaUpdatedAt))}
                          </span>
                          <span>{shipment.etaSource || "Manual ETA"}</span>
                          <time dateTime={shipment.etaUpdatedAt}>{formatDateTime(shipment.etaUpdatedAt)}</time>
                        </div>
                      ) : <span>Update time unavailable</span>}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </main>
  );
}
