import { useEffect, useMemo, useState } from "react";
import { ApiError, api, sessionExpiredEvent } from "./api";
import { formatDateTime, formatStatus, freshnessLabel, getFreshness } from "./format";
import {
  ArrowRight,
  ArrowUpRight,
  BarChart3,
  CalendarDays,
  Cable,
  Check,
  CheckCircle,
  Clock,
  LayoutDashboard,
  Package,
  RefreshCw,
  Search,
  Sparkles,
  Timer,
  Truck,
  Users,
  X,
  type LucideIcon,
} from "lucide-react";
import AppointmentScreen from "./AppointmentScreen";
import CustomerTrackingScreen from "./CustomerTrackingScreen";
import FleetScreen from "./FleetScreen";
import IntegrationSimulatorScreen from "./IntegrationSimulatorScreen";
import LoginScreen from "./LoginScreen";
import MilestoneScreen from "./MilestoneScreen";
import ReportsScreen from "./ReportsScreen";
import UserAdminScreen from "./UserAdminScreen";
import type {
  AssignmentResult,
  AuthUser,
  ContainerPage,
  ContainerRecord,
  ContainerStatus,
  ContainerStatusEvent,
  DashboardSummary,
  MatchRecommendation,
} from "./types";
import { containerStatuses } from "./types";

const statusClass: Record<ContainerStatus, string> = {
  READY_FOR_PICKUP: "ready",
  AWAITING_RELEASE: "waiting",
  AT_CFS: "cfs",
  IN_TRANSIT: "transit",
  DELIVERED: "delivered",
  EMPTY_RETURN_PENDING: "return",
};
const containerPageSize = 10;

const roleNames: Record<AuthUser["role"], string> = {
  ADMIN: "Administrator",
  DISPATCHER: "Dispatcher",
  FLEET_MANAGER: "Fleet manager",
  TRANSPORTER_OPERATOR: "Transporter operator",
  CUSTOMER_READ_ONLY: "Customer",
};

function ErrorNotice({ message, onRetry }: { message: string; onRetry?: () => void }) {
  return (
    <div className="notice notice-error" role="alert">
      <span>{message}</span>
      {onRetry && (
        <button className="text-button" type="button" onClick={onRetry}>
          Try again
        </button>
      )}
    </div>
  );
}

function StatCard({
  label,
  value,
  hint,
  Icon,
  accent,
}: {
  label: string;
  value: string | number;
  hint: string;
  Icon: LucideIcon;
  accent: string;
}) {
  return (
    <article className={`stat-card ${accent}`}>
      <div className="stat-top">
        <span className="stat-label">{label}</span>
        <span aria-hidden="true" className="stat-icon"><Icon size={15} strokeWidth={1.8} /></span>
      </div>
      <strong className="stat-value">{value}</strong>
      <span className="stat-hint">{hint}</span>
    </article>
  );
}

function FreshnessBadge({ timestamp }: { timestamp: string }) {
  const freshness = getFreshness(timestamp);
  return (
    <span className={`freshness freshness-${freshness}`}>
      <span aria-hidden="true" className="freshness-dot" />
      {freshnessLabel(freshness)}
    </span>
  );
}

function StatusTimeline({
  events,
  loading,
  error,
  onRetry,
}: {
  events: ContainerStatusEvent[];
  loading: boolean;
  error: string | null;
  onRetry: () => void;
}) {
  const chronologicalEvents = [...events].sort(
    (first, second) => Date.parse(first.occurredAt) - Date.parse(second.occurredAt),
  );

  return (
    <section className="status-timeline" aria-labelledby="status-timeline-title">
      <h3 id="status-timeline-title">Status timeline</h3>
      {error ? (
        <ErrorNotice message={error} onRetry={onRetry} />
      ) : loading ? (
        <div className="small-empty" role="status">Loading status events…</div>
      ) : chronologicalEvents.length === 0 ? (
        <div className="small-empty">No status events have been recorded for this container.</div>
      ) : (
        <ol className="timeline-list" aria-label="Container status events in chronological order">
          {chronologicalEvents.map((event) => (
            <li className="timeline-event" key={event.id}>
              <span className="timeline-marker" aria-hidden="true" />
              <div className="timeline-event-heading">
                <strong className={`status-pill status-${statusClass[event.status]}`}>
                  {formatStatus(event.status)}
                </strong>
                <span>{event.location.name} ({event.location.code}) · {event.location.type}</span>
              </div>
              <span className="timeline-source">Source: {event.source}</span>
              <div className="timeline-timestamps">
                <span>Occurred <time dateTime={event.occurredAt}>{formatDateTime(event.occurredAt)}</time></span>
                <span>Received <time dateTime={event.receivedAt}>{formatDateTime(event.receivedAt)}</time></span>
              </div>
            </li>
          ))}
        </ol>
      )}
    </section>
  );
}

function ContainerRow({
  container,
  selected,
  onSelect,
}: {
  container: ContainerRecord;
  selected: boolean;
  onSelect: () => void;
}) {
  return (
    <tr className={selected ? "selected-row" : undefined}>
      <td>
        <button
          className="container-select"
          type="button"
          aria-pressed={selected}
          aria-label={`View ${container.containerNumber}, ${formatStatus(container.status)}`}
          onClick={onSelect}
        >
          <strong>{container.containerNumber}</strong>
          <span>{container.shipmentReference}</span>
        </button>
      </td>
      <td>
        <strong className={`status-pill status-${statusClass[container.status]}`}>
          {formatStatus(container.status)}
        </strong>
      </td>
      <td>
        <strong className="table-primary">{container.location.name}</strong>
        <span className="table-secondary">{container.location.code} · {container.location.type}</span>
      </td>
      <td>
        <strong className="table-primary">{container.customerName}</strong>
        <span className="table-secondary">{container.equipmentType.replace("_", " ")}</span>
      </td>
      <td>
        <div className="source-cell eta-cell">
          <strong className="table-primary">{formatDateTime(container.etaAt)}</strong>
          {container.etaUpdatedAt ? (
            <>
              <FreshnessBadge timestamp={container.etaUpdatedAt} />
              <span className="table-secondary">{container.etaSource || "Manual ETA"}</span>
            </>
          ) : <span className="table-secondary">ETA freshness unavailable</span>}
        </div>
      </td>
      <td>
        <div className="source-cell">
          <FreshnessBadge timestamp={container.lastUpdatedAt} />
          <span className="table-secondary">{container.statusSource}</span>
          <time className="table-secondary" dateTime={container.lastUpdatedAt}>
            {formatDateTime(container.lastUpdatedAt)}
          </time>
        </div>
      </td>
    </tr>
  );
}

function RecommendationCard({
  recommendation,
  index,
  selected,
  onSelect,
}: {
  recommendation: MatchRecommendation;
  index: number;
  selected: boolean;
  onSelect: () => void;
}) {
  return (
    <label className={`recommendation-card ${selected ? "recommendation-selected" : ""}`}>
      <input
        type="radio"
        name="recommendation"
        value={`${recommendation.truckId}-${recommendation.driverId}`}
        checked={selected}
        onChange={onSelect}
        aria-label={`Select ${recommendation.vehicleRegistration} with ${recommendation.driverName}`}
      />
      <span className="recommendation-content">
        <span className="recommendation-heading">
          <span>
            <strong>{recommendation.vehicleRegistration}</strong>
            <small>{recommendation.transporterName}</small>
          </span>
          <span className="match-score">{recommendation.score}<small>match</small></span>
        </span>
        <span className="recommendation-driver">
          <span>{recommendation.driverName} <small>· {recommendation.driverId}</small></span>
          {index === 0 && <span className="top-choice">Top match</span>}
        </span>
        <span className="recommendation-meta">
          <span>{recommendation.distanceKm} km away</span>
          <span>{recommendation.equipmentType.replace("_", " ")}</span>
          <span>Available {formatDateTime(recommendation.availableFrom)}</span>
        </span>
        <span className="reason-list" aria-label="Recommendation reasons">
          {recommendation.reasons.map((reason) => <span key={reason}>{reason}</span>)}
        </span>
      </span>
    </label>
  );
}

function AssignmentDialog({
  container,
  recommendation,
  recommendationIndex,
  overrideReason,
  acknowledged,
  submitting,
  error,
  onReasonChange,
  onAcknowledgedChange,
  onClose,
  onConfirm,
}: {
  container: ContainerRecord;
  recommendation: MatchRecommendation;
  recommendationIndex: number;
  overrideReason: string;
  acknowledged: boolean;
  submitting: boolean;
  error: string | null;
  onReasonChange: (value: string) => void;
  onAcknowledgedChange: (value: boolean) => void;
  onClose: () => void;
  onConfirm: () => void;
}) {
  const isOverride = recommendationIndex > 0;
  const canConfirm =
    acknowledged && !submitting && (!isOverride || overrideReason.trim().length > 0);

  return (
    <div className="dialog-backdrop" role="presentation" onMouseDown={(event) => {
      if (event.target === event.currentTarget && !submitting) onClose();
    }}>
      <section
        className="assignment-dialog"
        role="dialog"
        aria-modal="true"
        aria-labelledby="assignment-dialog-title"
        aria-describedby="assignment-dialog-description"
      >
        <div className="dialog-heading">
          <span className="dialog-icon" aria-hidden="true"><Check size={18} strokeWidth={2} /></span>
          <button className="icon-button dialog-close" type="button" aria-label="Close assignment confirmation" onClick={onClose}>
            <X size={15} />
          </button>
          <p className="eyebrow">Dispatcher approval</p>
          <h2 id="assignment-dialog-title">Confirm assignment</h2>
          <p id="assignment-dialog-description">
            This will assign a truck and driver to <strong>{container.containerNumber}</strong>.
            No assignment is made until you confirm below.
          </p>
        </div>
        <div className="confirm-summary">
          <div><span>Truck</span><strong>{recommendation.vehicleRegistration}</strong></div>
          <div><span>Driver</span><strong>{recommendation.driverName}</strong></div>
          <div><span>Transporter</span><strong>{recommendation.transporterName}</strong></div>
        </div>
        {isOverride && (
          <div className="override-field">
            <label htmlFor="override-reason">Why are you choosing a non-top recommendation?</label>
            <textarea
              id="override-reason"
              value={overrideReason}
              onChange={(event) => onReasonChange(event.target.value)}
              placeholder="Explain the dispatch decision"
              rows={3}
              required
            />
            <span className="field-hint">A reason is required and will be recorded with this assignment.</span>
          </div>
        )}
        <label className="acknowledgement">
          <input
            type="checkbox"
            checked={acknowledged}
            onChange={(event) => onAcknowledgedChange(event.target.checked)}
          />
          <span>I have reviewed these details and approve this assignment.</span>
        </label>
        {error && <ErrorNotice message={error} />}
        <div className="dialog-actions">
          <button className="button button-secondary" type="button" onClick={onClose} disabled={submitting}>Cancel</button>
          <button className="button button-primary" type="button" onClick={onConfirm} disabled={!canConfirm}>
            {submitting ? "Assigning…" : "Confirm assignment"}
          </button>
        </div>
      </section>
    </div>
  );
}

function WorkspaceApp({ user, onLogout }: { user: AuthUser; onLogout: () => void }) {
  const canDispatch = user.role === "ADMIN" || user.role === "DISPATCHER";
  const canViewOperations = canDispatch || user.role === "TRANSPORTER_OPERATOR";
  const canViewReports = canDispatch;
  const canViewIntegrations = canDispatch;
  const canManageFleet = user.role === "ADMIN" || user.role === "FLEET_MANAGER" || user.role === "TRANSPORTER_OPERATOR";
  const [activePage, setActivePage] = useState<"operations" | "fleet" | "users" | "appointments" | "milestones" | "reports" | "integrations">(
    canViewOperations ? "operations" : "fleet",
  );
  const [fleetReloadVersion, setFleetReloadVersion] = useState(0);
  const [appointmentReloadVersion, setAppointmentReloadVersion] = useState(0);
  const [milestoneReloadVersion, setMilestoneReloadVersion] = useState(0);
  const [userAdminReloadVersion, setUserAdminReloadVersion] = useState(0);
  const [reportReloadVersion, setReportReloadVersion] = useState(0);
  const [integrationReloadVersion, setIntegrationReloadVersion] = useState(0);
  const [summary, setSummary] = useState<DashboardSummary | null>(null);
  const [summaryError, setSummaryError] = useState<string | null>(null);
  const [containers, setContainers] = useState<ContainerRecord[]>([]);
  const [containerPage, setContainerPage] = useState<ContainerPage | null>(null);
  const [pageNumber, setPageNumber] = useState(0);
  const [listError, setListError] = useState<string | null>(null);
  const [listLoading, setListLoading] = useState(true);
  const [query, setQuery] = useState("");
  const [debouncedQuery, setDebouncedQuery] = useState("");
  const [statusFilter, setStatusFilter] = useState<ContainerStatus | "">("");
  const [selectedId, setSelectedId] = useState<string | null>(null);
  const [detail, setDetail] = useState<ContainerRecord | null>(null);
  const [detailError, setDetailError] = useState<string | null>(null);
  const [detailLoading, setDetailLoading] = useState(false);
  const [statusEvents, setStatusEvents] = useState<ContainerStatusEvent[]>([]);
  const [statusEventsError, setStatusEventsError] = useState<string | null>(null);
  const [statusEventsLoading, setStatusEventsLoading] = useState(false);
  const [statusEventsVersion, setStatusEventsVersion] = useState(0);
  const [matches, setMatches] = useState<MatchRecommendation[]>([]);
  const [matchesError, setMatchesError] = useState<string | null>(null);
  const [matchesLoading, setMatchesLoading] = useState(false);
  const [selectedMatchIndex, setSelectedMatchIndex] = useState(0);
  const [dialogOpen, setDialogOpen] = useState(false);
  const [overrideReason, setOverrideReason] = useState("");
  const [acknowledged, setAcknowledged] = useState(false);
  const [assignmentLoading, setAssignmentLoading] = useState(false);
  const [assignmentError, setAssignmentError] = useState<string | null>(null);
  const [assignmentResult, setAssignmentResult] = useState<AssignmentResult | null>(null);
  const [refreshVersion, setRefreshVersion] = useState(0);

  useEffect(() => {
    const timer = window.setTimeout(() => setDebouncedQuery(query.trim()), 250);
    return () => window.clearTimeout(timer);
  }, [query]);

  useEffect(() => {
    const controller = new AbortController();
    setSummaryError(null);
    setSummary(null);
    api.getSummary(controller.signal)
      .then(setSummary)
      .catch((error: unknown) => {
        if (!controller.signal.aborted) {
          setSummary(null);
          setSummaryError(error instanceof Error ? error.message : "Could not load operations summary.");
        }
      });
    return () => controller.abort();
  }, [refreshVersion]);

  useEffect(() => {
    const controller = new AbortController();
    setListLoading(true);
    setListError(null);
    api.getContainerPage(
      { query: debouncedQuery, status: statusFilter || undefined },
      pageNumber,
      containerPageSize,
      controller.signal,
    )
      .then((result) => {
        setContainerPage(result);
        setContainers(result.content);
        setListLoading(false);
      })
      .catch((error: unknown) => {
        if (!controller.signal.aborted) {
          setContainers([]);
          setContainerPage(null);
          setListError(error instanceof Error ? error.message : "Could not load containers.");
          setListLoading(false);
        }
      });
    return () => controller.abort();
  }, [debouncedQuery, statusFilter, pageNumber, refreshVersion]);

  const selectedFromList = useMemo(
    () => containers.find((container) => container.id === selectedId) ?? containers[0] ?? null,
    [containers, selectedId],
  );
  const activeId = selectedFromList?.id ?? null;

  useEffect(() => {
    if (!activeId) {
      setDetail(null);
      setDetailError(null);
      setDetailLoading(false);
      setMatches([]);
      return;
    }
    const controller = new AbortController();
    setDetail(null);
    setDetailLoading(true);
    setDetailError(null);
    setMatches([]);
    setMatchesError(null);
    api.getContainer(activeId, controller.signal)
      .then((record) => setDetail(record))
      .catch((error: unknown) => {
        if (!controller.signal.aborted) {
          setDetailError(error instanceof Error ? error.message : "Could not load container details.");
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setDetailLoading(false);
      });
    return () => controller.abort();
  }, [activeId, refreshVersion]);

  useEffect(() => {
    if (!activeId) {
      setStatusEvents([]);
      setStatusEventsError(null);
      setStatusEventsLoading(false);
      return;
    }
    const controller = new AbortController();
    setStatusEvents([]);
    setStatusEventsLoading(true);
    setStatusEventsError(null);
    api.getContainerEvents(activeId, controller.signal)
      .then(setStatusEvents)
      .catch((error: unknown) => {
        if (!controller.signal.aborted) {
          setStatusEvents([]);
          setStatusEventsError(error instanceof Error ? error.message : "Could not load container status events.");
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setStatusEventsLoading(false);
      });
    return () => controller.abort();
  }, [activeId, refreshVersion, statusEventsVersion]);

  useEffect(() => {
    if (!canDispatch || !detail || detail.status !== "READY_FOR_PICKUP" || detail.assignmentId) {
      setMatches([]);
      setMatchesLoading(false);
      setMatchesError(null);
      return;
    }
    const controller = new AbortController();
    setMatchesLoading(true);
    setMatchesError(null);
    api.getMatches(detail.id, controller.signal)
      .then((recommendations) => {
        setMatches(recommendations);
        setSelectedMatchIndex(0);
      })
      .catch((error: unknown) => {
        if (!controller.signal.aborted) {
          setMatchesError(error instanceof Error ? error.message : "Could not load recommendations.");
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setMatchesLoading(false);
      });
    return () => controller.abort();
  }, [canDispatch, detail]);

  const selectedMatch = matches[selectedMatchIndex] ?? null;

  function openAssignmentDialog() {
    setOverrideReason("");
    setAcknowledged(false);
    setAssignmentError(null);
    setDialogOpen(true);
  }

  async function confirmAssignment() {
    if (!detail || !selectedMatch) return;
    setAssignmentLoading(true);
    setAssignmentError(null);
    try {
      const result = await api.createAssignment({
        containerId: detail.id,
        truckId: selectedMatch.truckId,
        driverId: selectedMatch.driverId,
        overrideReason: selectedMatchIndex > 0 ? overrideReason.trim() : null,
      });
      setAssignmentResult(result);
      setDialogOpen(false);
      setRefreshVersion((version) => version + 1);
    } catch (error) {
      setAssignmentError(error instanceof Error ? error.message : "Assignment could not be confirmed.");
    } finally {
      setAssignmentLoading(false);
    }
  }

  function retryAll() {
    setRefreshVersion((version) => version + 1);
  }

  function retryCurrentPage() {
    if (activePage === "fleet") {
      setFleetReloadVersion((version) => version + 1);
    } else if (activePage === "appointments") {
      setAppointmentReloadVersion((version) => version + 1);
    } else if (activePage === "milestones") {
      setMilestoneReloadVersion((version) => version + 1);
    } else if (activePage === "operations") {
      retryAll();
    } else if (activePage === "reports") {
      setReportReloadVersion((version) => version + 1);
    } else if (activePage === "integrations") {
      setIntegrationReloadVersion((version) => version + 1);
    } else {
      setUserAdminReloadVersion((version) => version + 1);
    }
  }

  function retryStatusEvents() {
    setStatusEventsVersion((version) => version + 1);
  }

  const listDescription = listLoading
    ? "Loading containers"
    : `${containerPage?.totalElements ?? 0} ${containerPage?.totalElements === 1 ? "container" : "containers"}`;
  const firstVisibleRecord = containerPage && containerPage.totalElements > 0
    ? containerPage.number * containerPage.size + 1
    : 0;
  const lastVisibleRecord = containerPage
    ? Math.min((containerPage.number + 1) * containerPage.size, containerPage.totalElements)
    : 0;

  return (
    <div className="app-shell">
      <aside className="sidebar">
        <a className="brand" href="#" aria-label="Harborline operations home">
          <span className="brand-mark" aria-hidden="true"><span /></span>
          <span>harborline<small>FREIGHT OPERATIONS</small></span>
        </a>
        <div className="workspace-label">WORKSPACE</div>
        <nav aria-label="Main navigation">
          {canViewOperations && (
            <button className={`nav-item ${activePage === "operations" ? "nav-active" : ""}`} type="button" aria-current={activePage === "operations" ? "page" : undefined} onClick={() => setActivePage("operations")}>
              <span className="nav-glyph" aria-hidden="true"><LayoutDashboard /></span> Operations
            </button>
          )}
          {canManageFleet && (
            <button className={`nav-item ${activePage === "fleet" ? "nav-active" : ""}`} type="button" aria-current={activePage === "fleet" ? "page" : undefined} onClick={() => setActivePage("fleet")}>
              <span className="nav-glyph" aria-hidden="true"><Truck /></span> Fleet
            </button>
          )}
          {(user.role === "ADMIN" || user.role === "DISPATCHER" || user.role === "TRANSPORTER_OPERATOR") && (
            <button className={`nav-item ${activePage === "appointments" ? "nav-active" : ""}`} type="button" aria-current={activePage === "appointments" ? "page" : undefined} onClick={() => setActivePage("appointments")}>
              <span className="nav-glyph" aria-hidden="true"><CalendarDays /></span> Gate appointments
            </button>
          )}
          {(user.role === "ADMIN" || user.role === "DISPATCHER" || user.role === "TRANSPORTER_OPERATOR") && (
            <button className={`nav-item ${activePage === "milestones" ? "nav-active" : ""}`} type="button" aria-current={activePage === "milestones" ? "page" : undefined} onClick={() => setActivePage("milestones")}>
              <span className="nav-glyph" aria-hidden="true"><CheckCircle /></span> Milestones
            </button>
          )}
          {user.role === "ADMIN" && (
            <button className={`nav-item ${activePage === "users" ? "nav-active" : ""}`} type="button" aria-current={activePage === "users" ? "page" : undefined} onClick={() => setActivePage("users")}>
              <span className="nav-glyph" aria-hidden="true"><Users /></span> Users
            </button>
          )}
          {canViewReports && (
            <button className={`nav-item ${activePage === "reports" ? "nav-active" : ""}`} type="button" aria-current={activePage === "reports" ? "page" : undefined} onClick={() => setActivePage("reports")}>
              <span className="nav-glyph" aria-hidden="true"><BarChart3 /></span> Reports
            </button>
          )}
          {canViewIntegrations && (
            <button className={`nav-item ${activePage === "integrations" ? "nav-active" : ""}`} type="button" aria-current={activePage === "integrations" ? "page" : undefined} onClick={() => setActivePage("integrations")}>
              <span className="nav-glyph" aria-hidden="true"><Cable /></span> Demo integrations
            </button>
          )}
          {canViewOperations && (
            <>
              <a className="nav-item nav-disabled" href="#containers" onClick={(event) => event.preventDefault()}>
                <span className="nav-glyph" aria-hidden="true"><Package /></span> Container board
              </a>
              <a className="nav-item nav-disabled" href="#dispatch" onClick={(event) => event.preventDefault()}>
                <span className="nav-glyph" aria-hidden="true"><ArrowUpRight /></span> Dispatch
              </a>
            </>
          )}
        </nav>
        <div className="sidebar-bottom">
          <div className="environment-badge"><span /> Local operations</div>
          <div className="profile">
            <div className="profile-avatar" aria-hidden="true">OP</div>
            <div><strong>{user.email}</strong><small>{roleNames[user.role]}</small></div>
          </div>
          <button className="text-button" type="button" onClick={onLogout}>Sign out</button>
        </div>
      </aside>

      <main className="main-content" id={activePage}>
        <header className="topbar">
          <div className="breadcrumb">Workspace <span>/</span> <strong>
            {activePage === "fleet" ? "Fleet" : activePage === "users" ? "User accounts" : activePage === "appointments" ? "Gate appointments" : activePage === "milestones" ? "Container milestones" : activePage === "reports" ? "Operational reports" : activePage === "integrations" ? "Demo integrations" : "Operations"}
          </strong></div>
          <div className="topbar-right">
            <span className="service-indicator"><span /> API-connected view</span>
            <button className="icon-button" type="button" aria-label={`Refresh ${activePage === "fleet" ? "fleet" : activePage === "users" ? "user" : activePage === "appointments" ? "gate appointment" : activePage === "milestones" ? "milestone" : activePage === "reports" ? "report" : activePage === "integrations" ? "integration" : "operations"} data`} onClick={retryCurrentPage}>
              <RefreshCw size={15} />
            </button>
          </div>
        </header>

        <div className="page-content">
          {activePage === "fleet" ? (
            <FleetScreen
              reloadVersion={fleetReloadVersion}
              allowTransporterCreation={user.role === "ADMIN" || user.role === "FLEET_MANAGER"}
            />
          ) : activePage === "appointments" ? (
            <AppointmentScreen role={user.role} reloadVersion={appointmentReloadVersion} />
          ) : activePage === "users" ? (
            <UserAdminScreen currentUser={user} reloadVersion={userAdminReloadVersion} />
          ) : activePage === "milestones" ? (
            <MilestoneScreen role={user.role} reloadVersion={milestoneReloadVersion} />
          ) : activePage === "reports" ? (
            <ReportsScreen reloadVersion={reportReloadVersion} />
          ) : activePage === "integrations" ? (
            <IntegrationSimulatorScreen reloadVersion={integrationReloadVersion} />
          ) : (
          <>
          <section className="page-heading">
            <div>
              <p className="eyebrow">OPERATIONS OVERVIEW</p>
              <h1>Good day, team <Sparkles className="heading-accent-icon" aria-hidden="true" size={16} /></h1>
              <p className="page-subtitle">A clear view of container movement and dispatch readiness.</p>
            </div>
            <div className="today-date">
              <span className="calendar-icon" aria-hidden="true"><CalendarDays size={16} /></span>
              <span><strong>Operations desk</strong><small>Status from recorded and demo feeds</small></span>
            </div>
          </section>

          <section aria-label="Container summary" className="stats-grid">
            {summaryError ? (
              <div className="summary-error"><ErrorNotice message={summaryError} onRetry={retryAll} /></div>
            ) : summary ? (
              <>
                <StatCard label="Total containers" value={summary.totalContainers} hint="Across active operations" Icon={Package} accent="stat-blue" />
                <StatCard label="Ready for pickup" value={summary.readyForPickup} hint="Eligible for dispatch" Icon={CheckCircle} accent="stat-green" />
                <StatCard label="Awaiting release" value={summary.awaitingRelease} hint="Pending terminal clearance" Icon={Clock} accent="stat-amber" />
                <StatCard label="In transit" value={summary.inTransit} hint="Currently on the road" Icon={Truck} accent="stat-violet" />
                <StatCard label="Average dwell" value={`${summary.averageDwellHours.toLocaleString(undefined, { maximumFractionDigits: 1 })}h`} hint="Hours at current location" Icon={Timer} accent="stat-slate" />
              </>
            ) : (
              <div className="stats-loading" role="status">Loading operations summary…</div>
            )}
          </section>

          <section className="workspace-grid" aria-label="Container operations workspace">
            <section className="panel container-panel" id="containers" aria-labelledby="container-list-title">
              <div className="panel-heading">
                <div>
                  <div className="panel-title-row">
                    <h2 id="container-list-title">Container board</h2>
                    <span className="count-badge" aria-live="polite">{listDescription}</span>
                  </div>
                  <p>Track status, location and source freshness at a glance.</p>
                </div>
                <span className="ready-chip"><span />{summary?.readyForPickup ?? "—"} ready</span>
              </div>
              <div className="filters">
                <div className="search-field">
                  <span className="search-icon" aria-hidden="true"><Search size={16} /></span>
                  <label className="sr-only" htmlFor="container-search">Search containers</label>
                  <input
                    id="container-search"
                    type="search"
                    placeholder="Search number, shipment, customer…"
                    value={query}
                    onChange={(event) => {
                      setQuery(event.target.value);
                      setPageNumber(0);
                    }}
                  />
                  {query && <button className="clear-search" type="button" aria-label="Clear search" onClick={() => { setQuery(""); setPageNumber(0); }}><X size={14} /></button>}
                </div>
                <label className="filter-select">
                  <span className="sr-only">Filter by status</span>
                  <select value={statusFilter} onChange={(event) => {
                    setStatusFilter(event.target.value as ContainerStatus | "");
                    setPageNumber(0);
                  }}>
                    <option value="">All statuses</option>
                    {containerStatuses.map((status) => <option key={status} value={status}>{formatStatus(status)}</option>)}
                  </select>
                </label>
              </div>
              {listError ? (
                <div className="panel-message"><ErrorNotice message={listError} onRetry={retryAll} /></div>
              ) : listLoading ? (
                <div className="panel-message" role="status">Loading container records…</div>
              ) : containers.length === 0 ? (
                <div className="empty-state">
                  <span className="empty-icon" aria-hidden="true"><Search size={20} /></span>
                  <strong>No containers found</strong>
                  <span>Try another search or clear the status filter.</span>
                  {(query || statusFilter) && <button className="text-button" type="button" onClick={() => { setQuery(""); setStatusFilter(""); setPageNumber(0); }}>Clear filters</button>}
                </div>
              ) : (
                <div className="table-scroll">
                  <table>
                    <thead>
                      <tr>
                        <th scope="col">Container / shipment</th>
                        <th scope="col">Status</th>
                        <th scope="col">Current location</th>
                        <th scope="col">Customer / equipment</th>
                        <th scope="col">Estimated arrival · source</th>
                        <th scope="col">Status source · updated</th>
                      </tr>
                    </thead>
                    <tbody>
                      {containers.map((container) => (
                        <ContainerRow
                          key={container.id}
                          container={container}
                          selected={container.id === activeId}
                          onSelect={() => {
                            setSelectedId(container.id);
                            setAssignmentResult(null);
                          }}
                        />
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
              <div className="list-footer">
                <span>{listLoading ? "Updating list…" : containerPage && containerPage.totalElements > 0
                  ? `Showing ${firstVisibleRecord}–${lastVisibleRecord} of ${containerPage.totalElements}`
                  : "Showing 0 records"}</span>
                <span>Search and status filters apply to this view</span>
              </div>
              {containerPage && containerPage.totalPages > 1 && (
                <nav className="pagination-controls" aria-label="Container pages">
                  <button
                    className="button button-secondary"
                    type="button"
                    onClick={() => setPageNumber((current) => Math.max(0, current - 1))}
                    disabled={containerPage.first || listLoading}
                  >
                    Previous
                  </button>
                  <span aria-live="polite">Page {containerPage.number + 1} of {containerPage.totalPages}</span>
                  <button
                    className="button button-secondary"
                    type="button"
                    onClick={() => setPageNumber((current) => Math.min(containerPage.totalPages - 1, current + 1))}
                    disabled={containerPage.last || listLoading}
                  >
                    Next
                  </button>
                </nav>
              )}
            </section>

            <aside className="panel detail-panel" aria-labelledby="detail-title">
              <div className="detail-panel-heading">
                <div>
                  <p className="eyebrow">CONTAINER DETAILS</p>
                  <h2 id="detail-title">Dispatch review</h2>
                </div>
                {detail && <span className={`status-pill status-${statusClass[detail.status]}`}>{formatStatus(detail.status)}</span>}
              </div>
              {listError ? (
                <div className="detail-empty">Container details are unavailable until the list can be loaded.</div>
              ) : detailLoading ? (
                <div className="detail-empty" role="status">Loading selected container…</div>
              ) : detailError ? (
                <div className="detail-content"><ErrorNotice message={detailError} onRetry={retryAll} /></div>
              ) : !detail ? (
                <div className="detail-empty">
                  <span className="detail-empty-icon" aria-hidden="true"><Package size={18} /></span>
                  <strong>Select a container</strong>
                  <span>Choose a row to review its details and dispatch options.</span>
                </div>
              ) : (
                <div className="detail-content">
                  <div className="container-identity">
                    <span className="container-symbol" aria-hidden="true"><Package size={18} /></span>
                    <div><h3>{detail.containerNumber}</h3><span>{detail.shipmentReference}</span></div>
                  </div>
                  <div className="detail-facts">
                    <div><span>Customer</span><strong>{detail.customerName}</strong></div>
                    <div><span>Current location</span><strong>{detail.location.name} <small>({detail.location.code})</small></strong></div>
                    <div><span>Equipment</span><strong>{detail.equipmentType.replace("_", " ")}</strong></div>
                    <div><span>Dwell time</span><strong>{detail.dwellHours.toLocaleString(undefined, { maximumFractionDigits: 1 })} hours</strong></div>
                    <div><span>Estimated arrival</span><strong>{formatDateTime(detail.etaAt)}</strong></div>
                  </div>
                  <div className="source-detail eta-source-detail">
                    <div className="source-detail-heading"><strong>ETA source · freshness</strong>
                      {detail.etaUpdatedAt && <FreshnessBadge timestamp={detail.etaUpdatedAt} />}
                    </div>
                    <span>{detail.etaSource || (detail.etaUpdatedAt ? "Manual ETA" : "ETA update time unavailable")}</span>
                    {detail.etaUpdatedAt && <time dateTime={detail.etaUpdatedAt}>Updated {formatDateTime(detail.etaUpdatedAt)}</time>}
                  </div>
                  <div className="source-detail">
                    <div className="source-detail-heading"><strong>Status source</strong><FreshnessBadge timestamp={detail.lastUpdatedAt} /></div>
                    <span>{detail.statusSource}</span>
                    <time dateTime={detail.lastUpdatedAt}>Updated {formatDateTime(detail.lastUpdatedAt)}</time>
                  </div>

                  <StatusTimeline
                    events={statusEvents}
                    loading={statusEventsLoading}
                    error={statusEventsError}
                    onRetry={retryStatusEvents}
                  />

                  {canDispatch ? (
                  <div className="recommendations">
                    <div className="recommendations-title">
                      <div><h3>Recommended capacity</h3><p>Ranked by fit for this pickup</p></div>
                    </div>
                    {detail.assignmentId && (
                      <div className="notice notice-success">
                        This container already has assignment <strong>{detail.assignmentId}</strong>.
                      </div>
                    )}
                    {assignmentResult && assignmentResult.containerId === detail.id && (
                      <div className="notice notice-success" role="status">
                        Assignment <strong>{assignmentResult.id}</strong> confirmed.
                      </div>
                    )}
                    {detail.status !== "READY_FOR_PICKUP" ? (
                      <div className="small-empty">Recommendations are available for containers ready for pickup.</div>
                    ) : detail.assignmentId ? null : matchesError ? (
                      <ErrorNotice message={matchesError} onRetry={retryAll} />
                    ) : matchesLoading ? (
                      <div className="small-empty" role="status">Finding eligible truck and driver options…</div>
                    ) : matches.length === 0 ? (
                      <div className="small-empty">No eligible truck and driver options are currently available.</div>
                    ) : (
                      <div className="recommendation-list">
                        {matches.map((recommendation, index) => (
                          <RecommendationCard
                            key={`${recommendation.truckId}-${recommendation.driverId}`}
                            recommendation={recommendation}
                            index={index}
                            selected={index === selectedMatchIndex}
                            onSelect={() => { setSelectedMatchIndex(index); setAssignmentResult(null); }}
                          />
                        ))}
                      </div>
                    )}
                    {detail.status === "READY_FOR_PICKUP" && !detail.assignmentId && matches.length > 0 && (
                      <button className="button button-primary assign-button" type="button" onClick={openAssignmentDialog}>
                        Review &amp; assign <ArrowRight aria-hidden="true" size={14} />
                      </button>
                    )}
                  </div>
                  ) : (
                    <div className="small-empty" role="status">
                      This job is assigned to your transporter. Contact your dispatcher for assignment changes.
                    </div>
                  )}
                </div>
              )}
            </aside>
          </section>
          <footer className="page-footer">
            <span>Harborline Operations</span>
            <span>Dispatches require explicit dispatcher confirmation.</span>
          </footer>
          </>
          )}
        </div>
      </main>

      {activePage === "operations" && dialogOpen && detail && selectedMatch && (
        <AssignmentDialog
          container={detail}
          recommendation={selectedMatch}
          recommendationIndex={selectedMatchIndex}
          overrideReason={overrideReason}
          acknowledged={acknowledged}
          submitting={assignmentLoading}
          error={assignmentError}
          onReasonChange={setOverrideReason}
          onAcknowledgedChange={setAcknowledged}
          onClose={() => setDialogOpen(false)}
          onConfirm={() => void confirmAssignment()}
        />
      )}
    </div>
  );
}

function App() {
  const [user, setUser] = useState<AuthUser | null>(null);
  const [authLoading, setAuthLoading] = useState(true);
  const [authError, setAuthError] = useState<string | null>(null);
  const [logoutError, setLogoutError] = useState<string | null>(null);
  const [authRetryVersion, setAuthRetryVersion] = useState(0);

  useEffect(() => {
    let active = true;
    const expireSession = () => {
      setUser(null);
      setAuthError(null);
      setAuthLoading(false);
    };
    window.addEventListener(sessionExpiredEvent, expireSession);
    setAuthLoading(true);
    setAuthError(null);
    api.getCurrentUser()
      .then((currentUser) => {
        if (active) setUser(currentUser);
      })
      .catch((error: unknown) => {
        if (!active) return;
        if (error instanceof ApiError && error.status === 401) {
          setUser(null);
        } else {
          setAuthError(error instanceof Error ? error.message : "Could not check the current sign-in.");
        }
      })
      .finally(() => {
        if (active) setAuthLoading(false);
      });
    return () => {
      active = false;
      window.removeEventListener(sessionExpiredEvent, expireSession);
    };
  }, [authRetryVersion]);

  async function signOut() {
    setLogoutError(null);
    try {
      await api.logout();
      setUser(null);
    } catch (error) {
      setLogoutError(error instanceof Error ? error.message : "Could not sign out.");
    }
  }

  if (authLoading) {
    return <main className="auth-page"><div className="small-empty" role="status">Checking your sign-in…</div></main>;
  }
  if (authError && !user) {
    return (
      <main className="auth-page">
        <section className="auth-card" role="alert">
          <div className="auth-brand">harborline<small>FREIGHT OPERATIONS</small></div>
          <h1>Sign-in unavailable</h1>
          <p>{authError}</p>
          <button className="button button-primary" type="button" onClick={() => setAuthRetryVersion((version) => version + 1)}>
            Try again
          </button>
        </section>
      </main>
    );
  }
  if (!user) {
    return <LoginScreen onLogin={(authenticatedUser) => { setLogoutError(null); setUser(authenticatedUser); }} />;
  }
  if (user.role === "CUSTOMER_READ_ONLY") {
    return <CustomerTrackingScreen
      user={user}
      logoutError={logoutError}
      onLogout={() => void signOut()}
    />;
  }
  return (
    <>
      {logoutError && <div className="session-error" role="alert">{logoutError}</div>}
      <WorkspaceApp user={user} onLogout={() => void signOut()} />
    </>
  );
}

export default App;
