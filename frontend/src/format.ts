import type { ContainerStatus } from "./types";

export function formatStatus(status: ContainerStatus): string {
  return status
    .split("_")
    .map((word) => word.charAt(0) + word.slice(1).toLowerCase())
    .join(" ");
}

export function formatDateTime(value: string | null): string {
  if (!value) return "Not available";
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return "Unknown time";
  return new Intl.DateTimeFormat(undefined, {
    month: "short",
    day: "numeric",
    hour: "numeric",
    minute: "2-digit",
  }).format(date);
}

export type Freshness = "fresh" | "aging" | "stale";

export function getFreshness(timestamp: string, now = Date.now()): Freshness {
  const updatedAt = new Date(timestamp).getTime();
  if (!Number.isFinite(updatedAt)) return "stale";
  const ageInMinutes = Math.max(0, now - updatedAt) / 60_000;
  if (ageInMinutes <= 15) return "fresh";
  if (ageInMinutes <= 60) return "aging";
  return "stale";
}

export function freshnessLabel(freshness: Freshness): string {
  if (freshness === "fresh") return "Fresh";
  if (freshness === "aging") return "Aging";
  return "Stale";
}
