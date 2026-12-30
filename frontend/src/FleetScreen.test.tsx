import { cleanup, render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import FleetScreen from "./FleetScreen";
import type { Transporter, Vehicle } from "./types";

const transporter: Transporter = {
  id: "tr-1",
  name: "Coastal Haulage",
  createdAt: "2026-12-30T08:00:00Z",
};

function installFleetApi(options: { initialTransporters?: Transporter[]; vehicleCreateResponses?: Response[] } = {}) {
  let vehicleCreateIndex = 0;
  const responses = options.vehicleCreateResponses ?? [];
  const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
    const url = String(input);
    if (url === "/api/v1/auth/csrf") return Response.json({ token: "test-csrf-token" });
    if (url === "/api/v1/transporters" && init?.method === "POST") {
      const body = JSON.parse(String(init.body)) as { name: string };
      return Response.json({ ...transporter, name: body.name }, { status: 201 });
    }
    if (url === "/api/v1/transporters") {
      return Response.json(options.initialTransporters ?? []);
    }
    if (url === "/api/v1/transporters/tr-1/vehicles" && init?.method === "POST") {
      const response = responses[vehicleCreateIndex];
      vehicleCreateIndex += 1;
      if (response) return response.clone();
      const body = JSON.parse(String(init.body)) as Omit<Vehicle, "id" | "transporterId">;
      return Response.json({ ...body, id: "veh-1", transporterId: "tr-1" }, { status: 201 });
    }
    if (url === "/api/v1/transporters/tr-1/vehicles") return Response.json([]);
    if (url === "/api/v1/transporters/tr-1/drivers" && init?.method === "POST") {
      return Response.json({ ...JSON.parse(String(init.body)), id: "drv-1", transporterId: "tr-1" }, { status: 201 });
    }
    if (url === "/api/v1/transporters/tr-1/drivers") return Response.json([]);
    return Response.json({ message: "Unexpected request" }, { status: 404 });
  });
  vi.stubGlobal("fetch", fetchMock);
  return fetchMock;
}

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

describe("fleet onboarding", () => {
  it("creates a transporter and selects it for fleet onboarding", async () => {
    const user = userEvent.setup();
    const fetchMock = installFleetApi();
    render(<FleetScreen reloadVersion={0} />);

    await user.type(await screen.findByLabelText("New transporter name"), "Harbor Freight");
    await user.click(screen.getByRole("button", { name: "Create transporter" }));

    expect(await screen.findByRole("heading", { name: "Vehicles" })).toBeInTheDocument();
    expect(screen.getByLabelText("Selected transporter")).toHaveValue("tr-1");
    const request = fetchMock.mock.calls.find(([url, init]) => String(url) === "/api/v1/transporters" && init?.method === "POST");
    expect(JSON.parse(String(request?.[1]?.body))).toEqual({ name: "Harbor Freight" });
    expect(screen.getByText("No vehicles registered for this transporter.")).toBeInTheDocument();
  });

  it("posts a vehicle with ISO UTC availability and offers retry after a server error", async () => {
    const user = userEvent.setup();
    const fetchMock = installFleetApi({
      initialTransporters: [transporter],
      vehicleCreateResponses: [
        Response.json({ message: "Vehicle registration already exists." }, { status: 409 }),
      ],
    });
    render(<FleetScreen reloadVersion={0} />);

    await user.type(await screen.findByLabelText("Vehicle registration"), "MH 04 AB 1234");
    await user.type(screen.getByLabelText("Current location"), "JNPA");
    await user.type(screen.getByLabelText("Distance (km)"), "12.5");
    await user.selectOptions(screen.getByLabelText("Equipment type"), "STANDARD");
    await user.type(screen.getByLabelText("Vehicle available from"), "2026-12-30T12:30");
    const addVehicle = screen.getByRole("button", { name: "Add vehicle" });
    await waitFor(() => expect(addVehicle).toBeEnabled());
    await user.click(addVehicle);

    const alert = await screen.findByRole("alert");
    expect(within(alert).getByText("Vehicle registration already exists.")).toBeInTheDocument();
    expect(await screen.findByRole("button", { name: "Try again" })).toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: "Try again" }));

    expect(await screen.findByText("MH 04 AB 1234")).toBeInTheDocument();
    const postRequests = fetchMock.mock.calls.filter(([url, init]) =>
      String(url) === "/api/v1/transporters/tr-1/vehicles" && init?.method === "POST",
    );
    expect(postRequests).toHaveLength(2);
    const postedBody = JSON.parse(String(postRequests[1][1]?.body));
    expect(postedBody).toEqual({
      vehicleRegistration: "MH 04 AB 1234",
      currentLocation: "JNPA",
      distanceKm: 12.5,
      equipmentType: "STANDARD",
      available: true,
      availableFrom: new Date("2026-12-30T12:30").toISOString(),
    });
    expect(postedBody.availableFrom).toMatch(/Z$/);
    await waitFor(() => expect(screen.queryByRole("alert")).not.toBeInTheDocument());
  });

  it("adds a driver to the selected transporter with an ISO UTC availability time", async () => {
    const user = userEvent.setup();
    const fetchMock = installFleetApi({ initialTransporters: [transporter] });
    render(<FleetScreen reloadVersion={0} />);

    await user.type(await screen.findByLabelText("Driver name"), "Driver 99");
    await user.type(screen.getByLabelText("Driver available from"), "2026-12-30T12:30");
    await user.click(screen.getByRole("button", { name: "Add driver" }));

    expect(await screen.findByText("Driver 99")).toBeInTheDocument();
    const request = fetchMock.mock.calls.find(([url, init]) =>
      String(url) === "/api/v1/transporters/tr-1/drivers" && init?.method === "POST",
    );
    expect(JSON.parse(String(request?.[1]?.body))).toEqual({
      name: "Driver 99",
      available: true,
      availableFrom: new Date("2026-12-30T12:30").toISOString(),
    });
  });
});
