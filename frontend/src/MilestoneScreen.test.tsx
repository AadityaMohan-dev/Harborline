import { cleanup, fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import MilestoneScreen from "./MilestoneScreen";
import type { ContainerRecord } from "./types";

const containers: ContainerRecord[] = [
  {
    id: "released-job",
    containerNumber: "REL-100",
    shipmentReference: "SHIP-100",
    customerName: "Acme",
    status: "AWAITING_RELEASE",
    location: { code: "PORT", name: "Port", type: "PORT" },
    lastUpdatedAt: "2026-12-30T08:00:00Z",
    statusSource: "Terminal",
    dwellHours: 2,
    etaAt: null,
    equipmentType: "STANDARD",
    assignmentId: "ASN-1",
  },
  {
    id: "ready-job",
    containerNumber: "RDY-200",
    shipmentReference: "SHIP-200",
    customerName: "Acme",
    status: "READY_FOR_PICKUP",
    location: { code: "PORT", name: "Port", type: "PORT" },
    lastUpdatedAt: "2026-12-30T08:00:00Z",
    statusSource: "Terminal",
    dwellHours: 2,
    etaAt: null,
    equipmentType: "STANDARD",
    assignmentId: null,
  },
  {
    id: "transit-job",
    containerNumber: "TRN-300",
    shipmentReference: "SHIP-300",
    customerName: "Acme",
    status: "IN_TRANSIT",
    location: { code: "ROAD", name: "On road", type: "ICD" },
    lastUpdatedAt: "2026-12-30T08:00:00Z",
    statusSource: "Carrier",
    dwellHours: 2,
    etaAt: null,
    equipmentType: "STANDARD",
    assignmentId: "ASN-3",
  },
];

function installApi(milestoneError?: string) {
  const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
    const url = String(input);
    if (url.startsWith("/api/v1/containers?")) {
      return Response.json({
        content: containers,
        number: 0,
        size: 100,
        totalElements: containers.length,
        totalPages: 1,
        first: true,
        last: true,
      });
    }
    if (url === "/api/v1/admin/notification-deliveries") {
      return Response.json([
        {
          id: "delivery-pending",
          containerNumber: "RDY-200",
          milestone: "IN_TRANSIT",
          status: "PENDING",
          attempts: 0,
          createdAt: "2026-12-30T08:00:00Z",
          nextAttemptAt: null,
          sentAt: null,
          lastError: null,
        },
        {
          id: "delivery-failed",
          containerNumber: "TRN-300",
          milestone: "DELAYED",
          status: "FAILED",
          attempts: 3,
          createdAt: "2026-12-30T07:00:00Z",
          nextAttemptAt: null,
          sentAt: null,
          lastError: "Mail service unavailable",
        },
        {
          id: "delivery-cancelled",
          containerNumber: "REL-100",
          milestone: "RELEASED",
          status: "CANCELLED",
          attempts: 0,
          createdAt: "2026-12-30T06:00:00Z",
          nextAttemptAt: null,
          sentAt: null,
          lastError: null,
        },
      ]);
    }
    if (url === "/api/v1/auth/csrf") return Response.json({ token: "csrf" });
    if (url.endsWith("/milestones") && init?.method === "POST") {
      if (milestoneError) return Response.json({ message: milestoneError }, { status: 409 });
      return Response.json({
        id: "event-1",
        containerId: "ready-job",
        status: "IN_TRANSIT",
        location: { code: "PORT", name: "Port", type: "PORT" },
        occurredAt: "2026-12-30T09:00:00Z",
        receivedAt: "2026-12-30T09:00:00Z",
        source: "OPERATOR",
        milestone: "IN_TRANSIT",
        note: null,
      });
    }
    return Response.json({ message: "Unexpected request" }, { status: 404 });
  });
  vi.stubGlobal("fetch", fetchMock);
  return fetchMock;
}

function futureLocalDateTime() {
  const date = new Date(Date.now() + 2 * 60 * 60_000);
  return new Date(date.getTime() - date.getTimezoneOffset() * 60_000).toISOString().slice(0, 16);
}

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

describe("container milestone screen", () => {
  it("limits transporter operators to assigned jobs and prevents release milestones", async () => {
    installApi();
    render(<MilestoneScreen role="TRANSPORTER_OPERATOR" reloadVersion={0} />);

    await screen.findByLabelText("Container");
    const containerSelect = screen.getByLabelText("Container");
    expect(within(containerSelect).queryByRole("option", { name: /RDY-200/ })).not.toBeInTheDocument();
    await userEvent.selectOptions(containerSelect, "released-job");
    expect(screen.getByLabelText("Milestone")).toHaveValue("");
    expect(within(screen.getByLabelText("Milestone")).queryByRole("option", { name: "Released" })).not.toBeInTheDocument();
  });

  it("offers only transitions valid for the selected container status", async () => {
    const user = userEvent.setup();
    installApi();
    render(<MilestoneScreen role="ADMIN" reloadVersion={0} />);
    const containerSelect = await screen.findByLabelText("Container");
    const milestoneSelect = screen.getByLabelText("Milestone");

    await user.selectOptions(containerSelect, "released-job");
    expect(milestoneSelect).toHaveValue("RELEASED");
    expect(within(milestoneSelect).getAllByRole("option")).toHaveLength(2);

    await user.selectOptions(containerSelect, "transit-job");
    expect(within(milestoneSelect).getByRole("option", { name: "Delayed" })).toBeInTheDocument();
    expect(within(milestoneSelect).getByRole("option", { name: "Delivered" })).toBeInTheDocument();
    expect(within(milestoneSelect).queryByRole("option", { name: "Released" })).not.toBeInTheDocument();
  });

  it("requires a future ETA for transit and submits the typed milestone contract", async () => {
    const user = userEvent.setup();
    const fetchMock = installApi();
    render(<MilestoneScreen role="ADMIN" reloadVersion={0} />);
    const containerSelect = await screen.findByLabelText("Container");
    await user.selectOptions(containerSelect, "ready-job");
    expect(screen.getByLabelText("Milestone")).toHaveValue("IN_TRANSIT");

    const etaInput = screen.getByLabelText("Estimated arrival");
    fireEvent.change(etaInput, { target: { value: "2020-01-01T10:00" } });
    await user.click(screen.getByRole("button", { name: "Record milestone" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("must be a future date");
    expect(fetchMock.mock.calls.some(([url]) => String(url).endsWith("/milestones"))).toBe(false);

    const futureEta = futureLocalDateTime();
    fireEvent.change(etaInput, { target: { value: futureEta } });
    await user.click(screen.getByRole("button", { name: "Record milestone" }));
    expect(await screen.findByRole("status")).toHaveTextContent("In transit recorded for RDY-200");
    expect(await screen.findByLabelText("Container")).toHaveValue("");
    await waitFor(() => {
      const request = fetchMock.mock.calls.find(([url]) => String(url).endsWith("/milestones"));
      expect(request).toBeDefined();
      expect(request?.[0]).toBe("/api/v1/containers/ready-job/milestones");
      expect(JSON.parse(String(request?.[1]?.body))).toEqual({
        milestone: "IN_TRANSIT",
        etaAt: new Date(futureEta).toISOString(),
      });
    });
  });

  it("requires a delay explanation and styles pending, failed, and cancelled deliveries distinctly", async () => {
    const user = userEvent.setup();
    installApi();
    render(<MilestoneScreen role="DISPATCHER" reloadVersion={0} />);
    await screen.findByText("PENDING");
    expect(screen.getByText("FAILED")).toBeInTheDocument();
    expect(screen.getByText("Mail service unavailable")).toBeInTheDocument();
    expect(screen.getByText("CANCELLED")).toHaveClass("delivery-state-cancelled");
    expect(screen.getByText("CANCELLED")).not.toHaveClass("delivery-state-failed");

    await user.selectOptions(await screen.findByLabelText("Container"), "transit-job");
    await user.selectOptions(screen.getByLabelText("Milestone"), "DELAYED");
    fireEvent.change(screen.getByLabelText("Estimated arrival"), { target: { value: futureLocalDateTime() } });
    await user.click(screen.getByRole("button", { name: "Record milestone" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("Add a note explaining the delay");
    await user.type(screen.getByLabelText("Delay reason"), "Road closure");
    await user.click(screen.getByRole("button", { name: "Record milestone" }));
    expect(await screen.findByRole("status")).toHaveTextContent("Delayed recorded for TRN-300");
  });

  it("shows a clear server validation error", async () => {
    const user = userEvent.setup();
    installApi("Container assignment is no longer active.");
    render(<MilestoneScreen role="ADMIN" reloadVersion={0} />);
    await user.selectOptions(await screen.findByLabelText("Container"), "ready-job");
    fireEvent.change(screen.getByLabelText("Estimated arrival"), { target: { value: futureLocalDateTime() } });
    await user.click(screen.getByRole("button", { name: "Record milestone" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("Container assignment is no longer active.");
  });
});
