import { cleanup, render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import App from "./App";
import type {
  AuthUser,
  ContainerRecord,
  ContainerStatusEvent,
  DashboardSummary,
  MatchRecommendation,
  OperationsReport,
} from "./types";

const container: ContainerRecord = {
  id: "CTR-1001",
  containerNumber: "TGHU1234567",
  shipmentReference: "SHP-88201",
  customerName: "Acme Imports",
  status: "READY_FOR_PICKUP",
  location: { code: "JNPA", name: "JNPA Terminal", type: "PORT" },
  lastUpdatedAt: "2026-12-30T08:00:00Z",
  statusSource: "Terminal feed",
  dwellHours: 6.5,
  etaAt: "2026-12-31T10:00:00Z",
  etaUpdatedAt: new Date().toISOString(),
  etaSource: "Manual ETA from dispatcher",
  equipmentType: "STANDARD",
  assignmentId: null,
};

const summary: DashboardSummary = {
  totalContainers: 1,
  readyForPickup: 1,
  awaitingRelease: 0,
  inTransit: 0,
  averageDwellHours: 6.5,
};

const operationsReport: OperationsReport = {
  generatedAt: "2026-12-30T08:30:00Z",
  totalContainers: 1,
  containersByStatus: { READY_FOR_PICKUP: 1 },
  dwell: { sampleSize: 1, averageReportedHours: 6.5 },
  transit: { completedTrips: 0, averageHours: null },
  transporterActivity: [{
    transporterId: "TRN-COASTAL",
    transporterName: "Coastal Haulage",
    confirmedAssignments: 1,
    deliveredAssignments: 0,
  }],
  unavailableMetrics: [{
    metric: "DETENTION_COST",
    reason: "Free-time rules and charge records are not stored.",
  }],
  dataNotes: ["Demo values are synthetic."],
};

const recommendations: MatchRecommendation[] = [
  {
    truckId: "TRK-21",
    vehicleRegistration: "MH 04 AB 1234",
    transporterName: "Coastal Haulage",
    driverId: "DRV-71",
    driverName: "Driver 71",
    currentLocation: "JNPA",
    distanceKm: 4.2,
    equipmentType: "STANDARD",
    availableFrom: "2026-12-30T09:00:00Z",
    score: 94,
    reasons: ["Equipment matches", "Available now", "Near pickup location"],
  },
  {
    truckId: "TRK-22",
    vehicleRegistration: "MH 04 CD 5678",
    transporterName: "Inland Freight",
    driverId: "DRV-72",
    driverName: "Driver 72",
    currentLocation: "Panvel",
    distanceKm: 12.5,
    equipmentType: "STANDARD",
    availableFrom: "2026-12-30T10:00:00Z",
    score: 82,
    reasons: ["Equipment matches", "Available later"],
  },
];

const adminUser: AuthUser = {
  id: "user-admin",
  email: "admin@test.local",
  role: "ADMIN",
  transporterId: null,
  customerName: null,
};

function installApiMock(
  eventResponses: Response[] = [Response.json([])],
  currentUser: AuthUser = adminUser,
  unauthenticated = false,
  totalContainers = 1,
) {
  let eventRequestIndex = 0;
  const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
    const url = String(input);
    if (url === "/api/v1/auth/me") {
      return unauthenticated
        ? Response.json({ message: "Authentication required" }, { status: 401 })
        : Response.json(currentUser);
    }
    if (url === "/api/v1/auth/csrf") return Response.json({ token: "test-csrf-token" });
    if (url === "/api/v1/auth/login" && init?.method === "POST") return Response.json(currentUser);
    if (url === "/api/v1/auth/logout" && init?.method === "POST") return new Response(null, { status: 204 });
    if (url === "/api/v1/customer/shipments") {
      return Response.json([{
        containerNumber: "TGHU1234567",
        shipmentReference: "SHP-88201",
        status: "IN_TRANSIT",
        etaAt: "2026-12-31T10:00:00Z",
        etaUpdatedAt: "2026-12-30T08:00:00Z",
        etaSource: "Manual update",
      }]);
    }
    if (url === "/api/v1/customer/notification-preferences") {
      if (init?.method === "PUT") return Response.json(JSON.parse(String(init.body)));
      return Response.json({ emailEnabled: false });
    }
    if (url === "/api/v1/admin/users") return Response.json([adminUser]);
    if (url === "/api/v1/transporters") {
      return Response.json([{ id: "TRN-COASTAL", name: "Coastal Haulage", createdAt: "2026-12-30T00:00:00Z" }]);
    }
    if (url === "/api/v1/dashboard/summary") return Response.json(summary);
    if (url === "/api/v1/reports/operations") return Response.json(operationsReport);
    if (url.startsWith("/api/v1/containers?")) {
      const requestUrl = new URL(url, "http://localhost");
      const size = Number(requestUrl.searchParams.get("size"));
      const pageNumber = Number(requestUrl.searchParams.get("page"));
      const totalPages = Math.ceil(totalContainers / size);
      return Response.json({
        content: [container],
        number: pageNumber,
        size,
        totalElements: totalContainers,
        totalPages,
        first: pageNumber === 0,
        last: pageNumber >= totalPages - 1,
      });
    }
    if (url === `/api/v1/containers/${container.id}`) return Response.json(container);
    if (url === `/api/v1/containers/${container.id}/events`) {
      const response = eventResponses[Math.min(eventRequestIndex, eventResponses.length - 1)];
      eventRequestIndex += 1;
      return response.clone();
    }
    if (url === `/api/v1/containers/${container.id}/matches`) return Response.json(recommendations);
    if (url === "/api/v1/assignments" && init?.method === "POST") {
      return Response.json({
        id: "ASN-5001",
        containerId: container.id,
        truckId: "TRK-22",
        driverId: "DRV-72",
        status: "CONFIRMED",
        createdAt: "2026-12-30T08:15:00Z",
      }, { status: 201 });
    }
    return Response.json({ message: "Unexpected request" }, { status: 404 });
  });
  vi.stubGlobal("fetch", fetchMock);
  return fetchMock;
}

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

describe("operations dispatch flow", () => {
  it("paginates the container board and shows the total matching records", async () => {
    const user = userEvent.setup();
    const fetchMock = installApiMock([Response.json([])], adminUser, false, 25);
    render(<App />);

    await screen.findByRole("heading", { name: "Good day, team" });
    expect(await screen.findByText("Showing 1–10 of 25")).toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: "Next" }));

    expect(await screen.findByText("Page 2 of 3")).toBeInTheDocument();
    expect(fetchMock).toHaveBeenCalledWith(
      expect.stringMatching(/\/api\/v1\/containers\?page=1&size=10/),
      expect.any(Object),
    );
    expect(screen.getByRole("button", { name: "Previous" })).toBeEnabled();
  });

  it.each(["ADMIN", "DISPATCHER", "TRANSPORTER_OPERATOR"] as const)("opens gate appointments and milestones for %s users", async (role) => {
    const user = userEvent.setup();
    const account: AuthUser = { ...adminUser, role };
    installApiMock([Response.json([])], account);
    render(<App />);

    await screen.findByRole("heading", { name: "Good day, team" });
    await user.click(screen.getByRole("button", { name: "Gate appointments" }));

    expect(await screen.findByRole("heading", { name: "Gate appointments" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Gate appointments" })).toHaveAttribute("aria-current", "page");
    await user.click(screen.getByRole("button", { name: "Milestones" }));
    expect(await screen.findByRole("heading", { name: "Container milestones" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Milestones" })).toHaveAttribute("aria-current", "page");
    if (role === "TRANSPORTER_OPERATOR") {
      expect(screen.queryByRole("button", { name: "Reports" })).not.toBeInTheDocument();
      expect(screen.queryByRole("heading", { name: "Email notification deliveries" })).not.toBeInTheDocument();
    } else {
      expect(screen.getByRole("button", { name: "Reports" })).toBeInTheDocument();
      expect(await screen.findByRole("heading", { name: "Email notification deliveries" })).toBeInTheDocument();
    }
  });

  it.each(["ADMIN", "DISPATCHER"] as const)("opens operational reports for %s users", async (role) => {
    const user = userEvent.setup();
    installApiMock([Response.json([])], { ...adminUser, role });
    render(<App />);

    await screen.findByRole("heading", { name: "Good day, team" });
    await user.click(screen.getByRole("button", { name: "Reports" }));

    expect(await screen.findByRole("heading", { name: "Operational reports" })).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "Transporter assignment activity" })).toBeInTheDocument();
    expect(screen.getByText("Detention cost")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Reports" })).toHaveAttribute("aria-current", "page");
  });

  it.each(["ADMIN", "DISPATCHER"] as const)("opens demo integrations for %s users", async (role) => {
    const user = userEvent.setup();
    installApiMock([Response.json([])], { ...adminUser, role });
    render(<App />);

    await screen.findByRole("heading", { name: "Good day, team" });
    await user.click(screen.getByRole("button", { name: "Demo integrations" }));

    expect(await screen.findByRole("heading", { name: "Demo integrations" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Demo integrations" })).toHaveAttribute("aria-current", "page");
  });

  it("does not show demo integrations to a transporter operator", async () => {
    installApiMock([Response.json([])], { ...adminUser, role: "TRANSPORTER_OPERATOR" });
    render(<App />);

    await screen.findByRole("heading", { name: "Good day, team" });
    expect(screen.queryByRole("button", { name: "Demo integrations" })).not.toBeInTheDocument();
  });

  it("opens fleet onboarding from the sidebar", async () => {
    const user = userEvent.setup();
    installApiMock();
    render(<App />);

    await screen.findByRole("heading", { name: "Good day, team" });
    await user.click(screen.getByRole("button", { name: /Fleet/ }));

    expect(await screen.findByRole("heading", { name: "Transporters & fleet" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /Fleet/ })).toHaveAttribute("aria-current", "page");
  });

  it("shows ETA source and update freshness in the dispatcher board and detail", async () => {
    installApiMock();
    render(<App />);

    await screen.findByRole("heading", { name: "Good day, team" });
    expect(await screen.findAllByText("Manual ETA from dispatcher")).toHaveLength(2);
    expect(screen.getAllByText("Fresh").length).toBeGreaterThanOrEqual(1);
  });

  it("shows sign-in for anonymous users and opens the workspace after login", async () => {
    const user = userEvent.setup();
    installApiMock([Response.json([])], adminUser, true);
    render(<App />);

    await user.type(await screen.findByLabelText("Email"), "admin@test.local");
    await user.type(screen.getByLabelText("Password"), "Local-Test-Password-27!");
    await user.click(screen.getByRole("button", { name: "Sign in" }));

    expect(await screen.findByRole("heading", { name: "Good day, team" })).toBeInTheDocument();
  });

  it("keeps customer accounts on status and ETA-only shipment tracking", async () => {
    const customer: AuthUser = {
      id: "user-customer",
      email: "customer@test.local",
      role: "CUSTOMER_READ_ONLY",
      transporterId: null,
      customerName: "Acme Imports",
    };
    installApiMock([Response.json([])], customer);
    render(<App />);

    expect(await screen.findByRole("heading", { name: "Your shipments" })).toBeInTheDocument();
    expect(screen.getByText("In Transit")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Operations" })).not.toBeInTheDocument();
    expect(screen.queryByText("JNPA Terminal")).not.toBeInTheDocument();
  });

  it("offers account administration to admins", async () => {
    const user = userEvent.setup();
    installApiMock();
    render(<App />);

    await user.click(await screen.findByRole("button", { name: "Users" }));

    expect(await screen.findByRole("heading", { name: "User accounts" })).toBeInTheDocument();
    expect(await screen.findAllByText("admin@test.local")).toHaveLength(2);
  });

  it("shows API status events in chronological order with their source and timestamps", async () => {
    const events: ContainerStatusEvent[] = [
      {
        id: "EVT-2",
        containerId: container.id,
        status: "IN_TRANSIT",
        location: { code: "MUM", name: "Mumbai", type: "ICD" },
        occurredAt: "2026-12-30T10:00:00Z",
        receivedAt: "2026-12-30T10:05:00Z",
        source: "Carrier feed",
      },
      {
        id: "EVT-1",
        containerId: container.id,
        status: "READY_FOR_PICKUP",
        location: { code: "JNPA", name: "JNPA Terminal", type: "PORT" },
        occurredAt: "2026-12-30T08:00:00Z",
        receivedAt: "2026-12-30T08:03:00Z",
        source: "Terminal feed",
      },
    ];
    const fetchMock = installApiMock([Response.json(events)]);
    render(<App />);

    const timeline = await screen.findByRole("list", { name: "Container status events in chronological order" });
    const timelineEvents = within(timeline).getAllByRole("listitem");
    expect(timelineEvents).toHaveLength(2);
    expect(timelineEvents[0]).toHaveTextContent("Ready For Pickup");
    expect(timelineEvents[0]).toHaveTextContent("Terminal feed");
    expect(timelineEvents[0]).toHaveTextContent("Occurred");
    expect(timelineEvents[0]).toHaveTextContent("Received");
    expect(within(timelineEvents[0]).getAllByRole("time").map((time) => time.getAttribute("datetime"))).toEqual([
      "2026-12-30T08:00:00Z",
      "2026-12-30T08:03:00Z",
    ]);
    expect(timelineEvents[1]).toHaveTextContent("In Transit");
    expect(timelineEvents[1]).toHaveTextContent("Carrier feed");
    expect(fetchMock).toHaveBeenCalledWith(
      `/api/v1/containers/${container.id}/events`,
      expect.objectContaining({ signal: expect.anything() }),
    );
  });

  it("allows retrying a failed status event request", async () => {
    const user = userEvent.setup();
    const event: ContainerStatusEvent = {
      id: "EVT-1",
      containerId: container.id,
      status: "READY_FOR_PICKUP",
      location: { code: "JNPA", name: "JNPA Terminal", type: "PORT" },
      occurredAt: "2026-12-30T08:00:00Z",
      receivedAt: "2026-12-30T08:03:00Z",
      source: "Terminal feed",
    };
    installApiMock([
      Response.json({ message: "Events are temporarily unavailable." }, { status: 503 }),
      Response.json([event]),
    ]);
    render(<App />);

    const timeline = await screen.findByRole("region", { name: "Status timeline" });
    expect(await within(timeline).findByText("Events are temporarily unavailable.")).toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: "Try again" }));
    expect(await within(timeline).findByText("Source: Terminal feed")).toBeInTheDocument();
  });

  it("shows an empty state when no status events are available", async () => {
    installApiMock([Response.json([])]);
    render(<App />);

    expect(await screen.findByText("No status events have been recorded for this container.")).toBeInTheDocument();
  });

  it("requires dispatcher approval and a reason before submitting a non-top recommendation", async () => {
    const user = userEvent.setup();
    const fetchMock = installApiMock();
    render(<App />);

    await screen.findByText("MH 04 AB 1234");
    await user.click(screen.getByRole("radio", { name: /MH 04 CD 5678 with Driver 72/ }));
    await user.click(screen.getByRole("button", { name: /Review & assign/ }));

    const dialog = screen.getByRole("dialog", { name: "Confirm assignment" });
    const confirmButton = within(dialog).getByRole("button", { name: "Confirm assignment" });
    expect(confirmButton).toBeDisabled();
    expect(fetchMock).not.toHaveBeenCalledWith(
      "/api/v1/assignments",
      expect.objectContaining({ method: "POST" }),
    );

    await user.click(within(dialog).getByRole("checkbox"));
    expect(confirmButton).toBeDisabled();
    await user.type(within(dialog).getByLabelText(/Why are you choosing a non-top recommendation/), "Closer pickup window");
    expect(confirmButton).toBeEnabled();

    await user.click(confirmButton);
    await waitFor(() => {
      const request = fetchMock.mock.calls.find(([url]) => url === "/api/v1/assignments");
      expect(request).toBeDefined();
      expect(JSON.parse(String(request?.[1]?.body))).toEqual({
        containerId: "CTR-1001",
        truckId: "TRK-22",
        driverId: "DRV-72",
        overrideReason: "Closer pickup window",
      });
    });
    expect(await screen.findByText("ASN-5001")).toBeInTheDocument();
  });

  it("shows a real API connection error instead of sample operations records", async () => {
    vi.stubGlobal("fetch", vi.fn(async (input: RequestInfo | URL) => {
      if (String(input) === "/api/v1/auth/me") return Response.json(adminUser);
      throw new Error("offline");
    }));
    render(<App />);

    expect(await screen.findAllByText(/operations service could not be reached/i)).toHaveLength(2);
    expect(screen.queryByText("TGHU1234567")).not.toBeInTheDocument();
    expect(screen.queryByText("42")).not.toBeInTheDocument();
  });
});
