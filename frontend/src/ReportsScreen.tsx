import { useEffect, useState } from "react";
import { api } from "./api";
import { formatDateTime, formatStatus } from "./format";
import type { ContainerStatus, OperationsReport } from "./types";
import { containerStatuses } from "./types";

const metricLabels: Record<string, string> = {
  DETENTION_COST: "Detention cost",
  GATE_WAIT_TIME: "Gate waiting time",
  TRANSPORTER_ON_TIME_RATE: "Transporter on-time rate",
  ETA_ACCURACY: "ETA accuracy",
};

function ReportsScreen({ reloadVersion }: { reloadVersion: number }) {
  const [report, setReport] = useState<OperationsReport | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [retryVersion, setRetryVersion] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    setLoading(true);
    setError(null);
    api.getOperationsReport(controller.signal)
      .then(setReport)
      .catch((failure: unknown) => {
        if (!controller.signal.aborted) {
          setReport(null);
          setError(failure instanceof Error ? failure.message : "Could not load operational reports.");
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });
    return () => controller.abort();
  }, [reloadVersion, retryVersion]);

  return (
    <section className="reports-screen">
      <header className="page-heading">
        <div>
          <p className="eyebrow">OPERATIONS MEASUREMENT</p>
          <h1>Operational reports</h1>
          <p className="page-subtitle">A snapshot of recorded container, transit, and transporter activity.</p>
        </div>
        {report && <div className="report-generated">Generated {formatDateTime(report.generatedAt)}</div>}
      </header>

      {error ? (
        <div className="notice notice-error" role="alert">
          {error}
          <button className="text-button" type="button" onClick={() => setRetryVersion((version) => version + 1)}>
            Try again
          </button>
        </div>
      ) : loading ? (
        <div className="panel-message" role="status">Loading operational reports…</div>
      ) : report ? (
        <>
          <section className="report-summary-grid" aria-label="Operational snapshot">
            <article className="report-summary-card">
              <span>Total containers</span>
              <strong>{report.totalContainers}</strong>
              <small>All persisted records</small>
            </article>
            <article className="report-summary-card">
              <span>Average reported dwell</span>
              <strong>{report.dwell.averageReportedHours.toLocaleString(undefined, { maximumFractionDigits: 1 })}h</strong>
              <small>{report.dwell.sampleSize} container records</small>
            </article>
            <article className="report-summary-card">
              <span>Recorded transit duration</span>
              <strong>
                {report.transit.averageHours === null
                  ? "—"
                  : `${report.transit.averageHours.toLocaleString(undefined, { maximumFractionDigits: 1 })}h`}
              </strong>
              <small>{report.transit.completedTrips} completed recorded trips</small>
            </article>
          </section>

          <section className="panel report-panel" aria-labelledby="status-counts-title">
            <div className="panel-heading">
              <div>
                <h2 id="status-counts-title">Containers by status</h2>
                <p>Counts include the current synthetic demo fixtures.</p>
              </div>
            </div>
            <div className="report-status-grid">
              {containerStatuses.map((status: ContainerStatus) => (
                <div className="report-status-row" key={status}>
                  <span>{formatStatus(status)}</span>
                  <strong>{report.containersByStatus[status] ?? 0}</strong>
                </div>
              ))}
            </div>
          </section>

          <section className="panel report-panel" aria-labelledby="transporter-activity-title">
            <div className="panel-heading">
              <div>
                <h2 id="transporter-activity-title">Transporter assignment activity</h2>
                <p>Counts show confirmed assignments and containers currently marked delivered; they are not service-quality scores.</p>
              </div>
            </div>
            {report.transporterActivity.length === 0 ? (
              <div className="panel-message">No confirmed transporter assignments have been recorded.</div>
            ) : (
              <div className="report-table-wrap">
                <table className="report-table">
                  <thead>
                    <tr><th scope="col">Transporter</th><th scope="col">Assignments</th><th scope="col">Delivered</th></tr>
                  </thead>
                  <tbody>
                    {report.transporterActivity.map((activity) => (
                      <tr key={activity.transporterId}>
                        <th scope="row">{activity.transporterName}</th>
                        <td>{activity.confirmedAssignments}</td>
                        <td>{activity.deliveredAssignments}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>

          <section className="panel report-panel" aria-labelledby="unavailable-metrics-title">
            <div className="panel-heading">
              <div>
                <h2 id="unavailable-metrics-title">Metrics needing more source data</h2>
                <p>These are intentionally not estimated from incomplete records.</p>
              </div>
            </div>
            <ul className="report-unavailable-list">
              {report.unavailableMetrics.map((item) => (
                <li key={item.metric}>
                  <strong>{metricLabels[item.metric] ?? item.metric}</strong>
                  <span>{item.reason}</span>
                </li>
              ))}
            </ul>
          </section>

          <section className="report-data-notes" aria-label="Report definitions">
            <h2>Data notes</h2>
            <ul>{report.dataNotes.map((note) => <li key={note}>{note}</li>)}</ul>
          </section>
        </>
      ) : null}
    </section>
  );
}

export default ReportsScreen;
