import { cleanup, render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import CustomerTrackingScreen from "./CustomerTrackingScreen";
import type { AuthUser } from "./types";

const customer: AuthUser = {
  id: "customer-1",
  email: "customer@example.test",
  role: "CUSTOMER_READ_ONLY",
  transporterId: null,
  customerName: "Example Customer",
};

function installApi(options: { emailEnabled?: boolean; updateError?: string } = {}) {
  const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
    const url = String(input);
    if (url === "/api/v1/auth/csrf") return Response.json({ token: "csrf" });
    if (url === "/api/v1/customer/shipments") {
      return Response.json([{
        containerNumber: "TGHU1234567",
        shipmentReference: "SHIP-1",
        status: "IN_TRANSIT",
        etaAt: "2026-12-31T10:00:00Z",
        etaUpdatedAt: new Date().toISOString(),
        etaSource: "Manual operator update",
      }]);
    }
    if (url === "/api/v1/customer/notification-preferences" && init?.method === "PUT") {
      if (options.updateError) return Response.json({ message: options.updateError }, { status: 503 });
      return Response.json(JSON.parse(String(init.body)));
    }
    if (url === "/api/v1/customer/notification-preferences") {
      return Response.json({ emailEnabled: options.emailEnabled ?? false });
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

describe("customer email preference and ETA display", () => {
  it("defaults the preference to off, saves an explicit opt-in, and shows ETA freshness", async () => {
    const user = userEvent.setup();
    const fetchMock = installApi();
    render(<CustomerTrackingScreen user={customer} onLogout={() => undefined} />);

    const emailToggle = await screen.findByRole("checkbox", { name: "Send me shipment milestone emails" });
    expect(emailToggle).not.toBeChecked();
    expect(screen.getByText("Manual operator update")).toBeInTheDocument();
    expect(screen.getByText("Fresh")).toBeInTheDocument();

    await user.click(emailToggle);
    expect(await screen.findByRole("status")).toHaveTextContent("Email notifications are enabled.");
    await waitFor(() => {
      const request = fetchMock.mock.calls.find(([, init]) => init?.method === "PUT");
      expect(request).toBeDefined();
      expect(JSON.parse(String(request?.[1]?.body))).toEqual({ emailEnabled: true });
    });
  });

  it("keeps the preference off and reports a clear save error if opt-in fails", async () => {
    const user = userEvent.setup();
    installApi({ updateError: "Preference could not be saved." });
    render(<CustomerTrackingScreen user={customer} onLogout={() => undefined} />);

    const emailToggle = await screen.findByRole("checkbox", { name: "Send me shipment milestone emails" });
    await user.click(emailToggle);
    expect(await screen.findByRole("alert")).toHaveTextContent("Preference could not be saved.");
    expect(emailToggle).not.toBeChecked();
  });

  it("honors a previously saved opt-in preference", async () => {
    installApi({ emailEnabled: true });
    render(<CustomerTrackingScreen user={customer} onLogout={() => undefined} />);
    expect(await screen.findByRole("checkbox", { name: "Send me shipment milestone emails" })).toBeChecked();
  });
});
