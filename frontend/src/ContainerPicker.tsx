import { useEffect, useMemo, useState } from "react";
import { api } from "./api";
import { formatStatus } from "./format";
import type { ContainerRecord } from "./types";

interface ContainerPickerProps {
  id: string;
  label: string;
  selected: ContainerRecord | null;
  onSelect: (container: ContainerRecord | null) => void;
  reloadVersion?: number;
  assignedOnly?: boolean;
  excludedAssignmentIds?: ReadonlySet<string>;
}

export default function ContainerPicker({
  id,
  label,
  selected,
  onSelect,
  reloadVersion = 0,
  assignedOnly = false,
  excludedAssignmentIds,
}: ContainerPickerProps) {
  const [searchText, setSearchText] = useState("");
  const [query, setQuery] = useState("");
  const [pageNumber, setPageNumber] = useState(0);
  const [retryVersion, setRetryVersion] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [page, setPage] = useState<Awaited<ReturnType<typeof api.getContainerPage>> | null>(null);

  useEffect(() => {
    const timeout = window.setTimeout(() => {
      setQuery(searchText.trim());
      setPageNumber(0);
    }, 250);
    return () => window.clearTimeout(timeout);
  }, [searchText]);

  useEffect(() => {
    const controller = new AbortController();
    setLoading(true);
    setError(null);
    api.getContainerPage({ query }, pageNumber, 20, controller.signal)
      .then(setPage)
      .catch((failure: unknown) => {
        if (!controller.signal.aborted) {
          setPage(null);
          setError(failure instanceof Error ? failure.message : "Could not load containers.");
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });
    return () => controller.abort();
  }, [query, pageNumber, reloadVersion, retryVersion]);

  const eligibleContainers = useMemo(
    () => (page?.content ?? []).filter((container) => {
      if (assignedOnly && container.assignmentId === null) return false;
      return !container.assignmentId || !excludedAssignmentIds?.has(container.assignmentId);
    }),
    [assignedOnly, excludedAssignmentIds, page],
  );
  const selectedIsOnPage = eligibleContainers.some((container) => container.id === selected?.id);

  return (
    <div className="container-picker">
      <input
        type="search"
        aria-label={`Search ${label.toLowerCase()}`}
        placeholder="Search number, shipment, or customer"
        value={searchText}
        onChange={(event) => setSearchText(event.target.value)}
      />
      {error ? (
        <div className="notice notice-error" role="alert">
          <span>{error}</span>
          <button className="text-button" type="button" onClick={() => setRetryVersion((version) => version + 1)}>
            Try again
          </button>
        </div>
      ) : (
        <>
          <select
            id={id}
            aria-label={label}
            value={selected?.id ?? ""}
            disabled={loading && !page}
            onChange={(event) => {
              const next = eligibleContainers.find((container) => container.id === event.target.value) ?? null;
              onSelect(next);
            }}
            required
          >
            <option value="">
              {eligibleContainers.length ? "Select a container" : "No eligible containers on this page"}
            </option>
            {selected && !selectedIsOnPage && (
              <option value={selected.id}>
                {selected.containerNumber} · {formatStatus(selected.status)}
              </option>
            )}
            {eligibleContainers.map((container) => (
              <option key={container.id} value={container.id}>
                {container.containerNumber} · {formatStatus(container.status)}
              </option>
            ))}
          </select>
          {page && (
            <div className="container-picker-footer" aria-live="polite">
              <span>
                Page {page.number + 1} of {Math.max(page.totalPages, 1)}
                {loading ? " · Updating…" : ` · ${eligibleContainers.length} eligible here`}
              </span>
              <div>
                <button
                  className="text-button"
                  type="button"
                  onClick={() => setPageNumber((current) => Math.max(0, current - 1))}
                  disabled={loading || page.first}
                >
                  Previous
                </button>
                <button
                  className="text-button"
                  type="button"
                  onClick={() => setPageNumber((current) => current + 1)}
                  disabled={loading || page.last}
                >
                  Next
                </button>
              </div>
            </div>
          )}
          {loading && !page && <span className="container-picker-status" role="status">Loading containers…</span>}
          {page && page.totalElements === 0 && !loading && (
            <span className="container-picker-status">No containers match this search.</span>
          )}
        </>
      )}
    </div>
  );
}
