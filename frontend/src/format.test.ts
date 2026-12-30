import { describe, expect, it } from "vitest";
import { formatStatus, freshnessLabel, getFreshness } from "./format";

describe("operations formatting", () => {
  it("labels source freshness using the status timestamp", () => {
    const now = Date.parse("2026-12-30T10:00:00Z");
    expect(freshnessLabel(getFreshness("2026-12-30T09:55:00Z", now))).toBe("Fresh");
    expect(freshnessLabel(getFreshness("2026-12-30T09:20:00Z", now))).toBe("Aging");
    expect(freshnessLabel(getFreshness("2026-12-30T08:00:00Z", now))).toBe("Stale");
    expect(freshnessLabel(getFreshness("invalid", now))).toBe("Stale");
  });

  it("renders API status values as readable labels", () => {
    expect(formatStatus("READY_FOR_PICKUP")).toBe("Ready For Pickup");
  });
});
