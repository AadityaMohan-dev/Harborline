import { cleanup, render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import IntegrationSimulatorScreen from "./IntegrationSimulatorScreen";
import type { ContainerRecord, MockStatusEventRequest, MockStatusEventResponse } from "./types";

const container: ContainerRecord = {
  id: "CTR-1010",
  containerNumber: "TGHU0123465",
  shipmentReference: "SHP-88210",
  customerName: "Metro Retail",
  status: "AT_CFS",
  location: { code: "CFS-MUM", name: "Mumbai CFS", type: "CFS" },
  lastUpdatedAt: "2026-12-30T08:00:00Z",
  statusSource: "Demo data",
  dwellHours: 9,
  etaAt: null,
  equipmentType: "STANDARD",
  assignmentId: null,
};

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

describe("IntegrationSimulatorScreen", () => {
  it("submits a normalized demo event and explains the simulated connection", async () => {
    const user = userEvent.setup();
    let submittedEvent: MockStatusEventRequest | null = null;
    const response: MockStatusEventResponse = {
      event: {
        id: "event-demo-1",
        containerId: container.id,
        status: "READY_FOR_PICKUP",
        location: { code: "JNPA", name: "JNPA Terminal", type: "PORT" },
        occurredAt: "2026-12-30T09:00:00Z",
        receivedAt: "2026-12-30T09:00:02Z",
        source: "PORT",
      },
      sourceEventId: "demo-port-test-1",
      duplicate: false,
      currentStateUpdated: true,
    };
    const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input);
      if (url.startsWith("/api/v1/containers?")) {
        return Response.json({
          content: [container],
          number: 0,
          size: 100,
          totalElements: 1,
          totalPages: 1,
          first: true,
          last: true,
        });
      }
      if (url === "/api/v1/auth/csrf") return Response.json({ token: "test-csrf-token" });
      if (url === "/api/v1/integrations/mock/status-events" && init?.method === "POST") {
        submittedEvent = JSON.parse(String(init.body)) as MockStatusEventRequest;
        return Response.json(response, { status: 201 });
      }
      return Response.json({ message: "Unexpected request" }, { status: 404 });
    });
    vi.stubGlobal("fetch", fetchMock);

    render(<IntegrationSimulatorScreen reloadVersion={0} />);

    expect(await screen.findByRole("heading", { name: "Demo integrations" })).toBeInTheDocument();
    expect(screen.getByText(/These are simulator profiles, not real partnerships/)).toBeInTheDocument();
    await user.selectOptions(screen.getByLabelText("Demo source"), "PORT");
    await user.selectOptions(await screen.findByLabelText("Container"), container.id);
    await user.clear(screen.getByLabelText("Source event ID"));
    await user.type(screen.getByLabelText("Source event ID"), "demo-port-test-1");
    await user.click(screen.getByRole("button", { name: "Send demo event" }));

    expect(await screen.findByText(/Demo event saved and current container status updated/)).toBeInTheDocument();
    await waitFor(() => expect(submittedEvent).not.toBeNull());
    expect(submittedEvent).toMatchObject({
      sourceSystem: "PORT",
      sourceEventId: "demo-port-test-1",
      containerNumber: container.containerNumber,
      status: "READY_FOR_PICKUP",
      locationCode: "JNPA",
      locationType: "PORT",
    });
  });
});
