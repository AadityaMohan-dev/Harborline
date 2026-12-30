import { cleanup, render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import AppointmentScreen from "./AppointmentScreen";
import type { Appointment, ContainerRecord, GateWindow } from "./types";

const assignedContainer: ContainerRecord = {
  id: "container-assigned",
  containerNumber: "TGHU1234567",
  shipmentReference: "SHIP-1",
  customerName: "Example Customer",
  status: "READY_FOR_PICKUP",
  location: { code: "LOC-1", name: "Location 1", type: "PORT" },
  lastUpdatedAt: "2026-12-30T08:00:00Z",
  statusSource: "Test",
  dwellHours: 1,
  etaAt: null,
  equipmentType: "STANDARD",
  assignmentId: "assignment-1",
};

const unassignedContainer: ContainerRecord = { ...assignedContainer, id: "container-unassigned", containerNumber: "MSCU7654321", assignmentId: null };
const bookedContainer: ContainerRecord = { ...assignedContainer, id: "container-booked", containerNumber: "BOOKED1234567", assignmentId: "assignment-booked" };

const fullWindow: GateWindow = {
  id: "window-full",
  locationCode: "LOC-1",
  gateCode: "GATE-1",
  startsAt: "2030-01-01T10:00:00Z",
  endsAt: "2030-01-01T10:30:00Z",
  capacity: 1,
  bookedCount: 1,
  remainingCapacity: 0,
};

const openWindow: GateWindow = {
  ...fullWindow,
  id: "window-open",
  gateCode: "GATE-2",
  startsAt: "2030-01-01T11:00:00Z",
  endsAt: "2030-01-01T11:30:00Z",
  capacity: 3,
  bookedCount: 1,
  remainingCapacity: 2,
};

const activeAppointment: Appointment = {
  id: "appointment-1",
  assignmentId: "assignment-booked",
  containerId: bookedContainer.id,
  containerNumber: bookedContainer.containerNumber,
  transporterId: "transporter-1",
  transporterName: "Coastal Haulage",
  gateWindowId: openWindow.id,
  locationCode: openWindow.locationCode,
  gateCode: openWindow.gateCode,
  startsAt: openWindow.startsAt,
  endsAt: openWindow.endsAt,
  status: "BOOKED",
  bookedBy: "operator@example.test",
  bookedAt: "2026-12-30T08:00:00Z",
};

function installApiMock(options: { failFirstWindowLoad?: boolean } = {}) {
  let gateWindows = [fullWindow, openWindow];
  let appointments: Appointment[] = [activeAppointment];
  let failGateWindowLoad = options.failFirstWindowLoad ?? false;
  const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
    const url = String(input);
    if (url === "/api/v1/auth/csrf") return Response.json({ token: "test-csrf-token" });
    if (url === "/api/v1/gate-windows" && !init?.method) {
      if (failGateWindowLoad) {
        failGateWindowLoad = false;
        return Response.json({ message: "Gate windows are unavailable." }, { status: 503 });
      }
      return Response.json(gateWindows);
    }
    if (url === "/api/v1/gate-windows" && init?.method === "POST") {
      const request = JSON.parse(String(init.body)) as GateWindow;
      const created = { ...request, id: "window-created", bookedCount: 0, remainingCapacity: request.capacity };
      gateWindows = [...gateWindows, created];
      return Response.json(created, { status: 201 });
    }
    if (url === "/api/v1/appointments" && !init?.method) return Response.json(appointments);
    if (url === "/api/v1/appointments" && init?.method === "POST") {
      const request = JSON.parse(String(init.body)) as { assignmentId: string; gateWindowId: string };
      const window = gateWindows.find((record) => record.id === request.gateWindowId)!;
      const created = { ...activeAppointment, id: "appointment-created", assignmentId: request.assignmentId, gateWindowId: window.id, gateCode: window.gateCode };
      appointments = [...appointments, created];
      gateWindows = gateWindows.map((record) => record.id === window.id
        ? { ...record, bookedCount: record.bookedCount + 1, remainingCapacity: record.remainingCapacity - 1 }
        : record);
      return Response.json(created, { status: 201 });
    }
    if (url === `/api/v1/appointments/${activeAppointment.id}` && init?.method === "DELETE") {
      appointments = appointments.filter((appointment) => appointment.id !== activeAppointment.id);
      return new Response(null, { status: 204 });
    }
    if (url.startsWith("/api/v1/containers?")) {
      const content = [assignedContainer, bookedContainer, unassignedContainer];
      return Response.json({
        content,
        number: 0,
        size: 100,
        totalElements: content.length,
        totalPages: 1,
        first: true,
        last: true,
      });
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

describe("gate appointments", () => {
  it("limits booking to assigned containers, shows capacity and disables full windows", async () => {
    const user = userEvent.setup();
    const fetchMock = installApiMock();
    render(<AppointmentScreen role="TRANSPORTER_OPERATOR" reloadVersion={0} />);

    const containerSelect = await screen.findByLabelText("Assigned container");
    await screen.findByRole("option", { name: /TGHU1234567/ });
    expect(within(containerSelect).getByRole("option", { name: /TGHU1234567/ })).toBeInTheDocument();
    expect(within(containerSelect).queryByRole("option", { name: bookedContainer.containerNumber })).not.toBeInTheDocument();
    expect(await screen.findByText("Capacity: 1 of 3 booked · 2 remaining")).toBeInTheDocument();
    expect(screen.getByRole("option", { name: /GATE-1.*0 spaces left/ })).toBeDisabled();
    expect(screen.queryByRole("heading", { name: "Create a gate window" })).not.toBeInTheDocument();

    await user.selectOptions(containerSelect, assignedContainer.id);
    await user.click(screen.getByRole("button", { name: "Book appointment" }));
    await waitFor(() => expect(fetchMock).toHaveBeenCalledWith(
      "/api/v1/appointments",
      expect.objectContaining({ method: "POST", body: JSON.stringify({ assignmentId: "assignment-1", gateWindowId: "window-open" }) }),
    ));

    expect(await screen.findByText("Gate appointment booked.")).toBeInTheDocument();
    expect(await screen.findByText("2 appointments")).toBeInTheDocument();
  });

  it("creates 30-minute windows for dispatch roles and cancels active appointments", async () => {
    const user = userEvent.setup();
    const fetchMock = installApiMock();
    render(<AppointmentScreen role="DISPATCHER" reloadVersion={0} />);

    await screen.findByRole("heading", { name: "Create a gate window" });
    await user.type(screen.getByLabelText("Location code"), "LOC-2");
    await user.type(screen.getByLabelText("Gate code"), "GATE-3");
    await user.clear(screen.getByLabelText("Start time"));
    await user.type(screen.getByLabelText("Start time"), "2030-01-02T10:00");
    await user.clear(screen.getByLabelText("Capacity"));
    await user.type(screen.getByLabelText("Capacity"), "4");
    await user.click(screen.getByRole("button", { name: "Create window" }));

    await waitFor(() => {
      const request = fetchMock.mock.calls.find(([url, init]) => String(url) === "/api/v1/gate-windows" && init?.method === "POST");
      expect(request).toBeDefined();
      const expectedStart = new Date("2030-01-02T10:00").toISOString();
      expect(JSON.parse(String(request?.[1]?.body))).toEqual({
        locationCode: "LOC-2",
        gateCode: "GATE-3",
        startsAt: expectedStart,
        endsAt: new Date(new Date(expectedStart).getTime() + 30 * 60_000).toISOString(),
        capacity: 4,
      });
    });
    expect(await screen.findByText("Gate window created.")).toBeInTheDocument();

    await user.click((await screen.findAllByRole("button", { name: "Cancel" }))[0]);
    await waitFor(() => expect(fetchMock).toHaveBeenCalledWith(
      `/api/v1/appointments/${activeAppointment.id}`,
      expect.objectContaining({ method: "DELETE" }),
    ));
    expect(await screen.findByText("Gate appointment cancelled.")).toBeInTheDocument();
  });

  it("shows loading errors and retries the API request", async () => {
    const user = userEvent.setup();
    installApiMock({ failFirstWindowLoad: true });
    render(<AppointmentScreen role="ADMIN" reloadVersion={0} />);

    expect(await screen.findByText("Gate windows are unavailable.")).toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: "Try again" }));
    expect(await screen.findByRole("heading", { name: "Active appointments" })).toBeInTheDocument();
    expect(await screen.findByRole("option", { name: /TGHU1234567/ })).toBeInTheDocument();
  });
});
