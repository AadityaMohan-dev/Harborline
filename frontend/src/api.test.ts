import { afterEach, describe, expect, it, vi } from "vitest";
import { api, clearApiCache } from "./api";
import type { ContainerPage, MockStatusEventRequest, MockStatusEventResponse } from "./types";

const page: ContainerPage = {
  content: [],
  number: 0,
  size: 10,
  totalElements: 0,
  totalPages: 0,
  first: true,
  last: true,
};

const eventRequest: MockStatusEventRequest = {
  sourceSystem: "CFS",
  sourceEventId: "test-event-1",
  containerNumber: "TGHU0123456",
  status: "READY_FOR_PICKUP",
  locationCode: "CFS-MUM",
  locationName: "Mumbai CFS",
  locationType: "CFS",
  occurredAt: "2026-12-30T09:00:00Z",
};

const eventResponse: MockStatusEventResponse = {
  event: {
    id: "event-1",
    containerId: "CTR-1001",
    status: "READY_FOR_PICKUP",
    location: { code: "CFS-MUM", name: "Mumbai CFS", type: "CFS" },
    occurredAt: eventRequest.occurredAt,
    receivedAt: eventRequest.occurredAt,
    source: "CFS",
  },
  sourceEventId: eventRequest.sourceEventId,
  duplicate: false,
  currentStateUpdated: true,
};

afterEach(() => {
  clearApiCache();
  vi.unstubAllGlobals();
  vi.useRealTimers();
});

describe("API GET cache", () => {
  it("reuses fresh page responses and expires cached data", async () => {
    vi.useFakeTimers();
    const fetchMock = vi.fn(async () => Response.json(page));
    vi.stubGlobal("fetch", fetchMock);

    await api.getContainerPage({}, 0, 10);
    await api.getContainerPage({}, 0, 10);
    expect(fetchMock).toHaveBeenCalledTimes(1);

    vi.advanceTimersByTime(20_001);
    await api.getContainerPage({}, 0, 10);
    expect(fetchMock).toHaveBeenCalledTimes(2);
  });

  it("invalidates cached reads after a successful status write", async () => {
    const fetchMock = vi.fn(async (input: RequestInfo | URL) => {
      const url = String(input);
      if (url === "/api/v1/auth/csrf") return Response.json({ token: "csrf-token" });
      if (url === "/api/v1/integrations/mock/status-events") return Response.json(eventResponse);
      return Response.json(page);
    });
    vi.stubGlobal("fetch", fetchMock);

    await api.getContainerPage({}, 0, 10);
    await api.getContainerPage({}, 0, 10);
    expect(fetchMock).toHaveBeenCalledTimes(1);

    await api.ingestMockStatusEvent(eventRequest);
    await api.getContainerPage({}, 0, 10);
    expect(fetchMock).toHaveBeenCalledTimes(4);
  });
});
