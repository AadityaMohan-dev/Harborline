import { cleanup, render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import ContainerPicker from "./ContainerPicker";
import type { ContainerPage, ContainerRecord } from "./types";

const firstContainer: ContainerRecord = {
  id: "container-1",
  containerNumber: "TGHU0000001",
  shipmentReference: "SHIP-1",
  customerName: "Example Customer",
  status: "READY_FOR_PICKUP",
  location: { code: "PORT", name: "Port", type: "PORT" },
  lastUpdatedAt: "2026-12-30T08:00:00Z",
  statusSource: "Test",
  dwellHours: 1,
  etaAt: null,
  equipmentType: "STANDARD",
  assignmentId: "assignment-1",
};

const searchedContainer = { ...firstContainer, id: "container-match", containerNumber: "MATCH0000001" };

function containerPage(content: ContainerRecord[], number: number, totalElements: number): ContainerPage {
  const totalPages = Math.ceil(totalElements / 20);
  return {
    content,
    number,
    size: 20,
    totalElements,
    totalPages,
    first: number === 0,
    last: number >= totalPages - 1,
  };
}

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

describe("ContainerPicker", () => {
  it("requests only the visible page and supports server-side search", async () => {
    const user = userEvent.setup();
    const fetchMock = vi.fn(async (input: RequestInfo | URL) => {
      const url = new URL(String(input), "http://localhost");
      const query = url.searchParams.get("query") ?? "";
      const page = Number(url.searchParams.get("page") ?? 0);
      if (query) return Response.json(containerPage([searchedContainer], 0, 1));
      return Response.json(containerPage(page === 0 ? [firstContainer] : [], page, 45));
    });
    vi.stubGlobal("fetch", fetchMock);
    const onSelect = vi.fn();

    render(
      <ContainerPicker
        id="test-container"
        label="Container"
        selected={null}
        onSelect={onSelect}
      />,
    );

    expect(await screen.findByRole("option", { name: /TGHU0000001/ })).toBeInTheDocument();
    expect(screen.getByText("Page 1 of 3 · 1 eligible here")).toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: "Next" }));
    await waitFor(() => {
      expect(fetchMock).toHaveBeenCalledWith(
        expect.stringContaining("page=1"),
        expect.anything(),
      );
    });
    expect(await screen.findByText("Page 2 of 3 · 0 eligible here")).toBeInTheDocument();

    await user.type(screen.getByRole("searchbox", { name: "Search container" }), "MATCH");
    expect(await screen.findByRole("option", { name: /MATCH0000001/ })).toBeInTheDocument();
    expect(fetchMock).toHaveBeenCalledWith(
      expect.stringContaining("query=MATCH"),
      expect.anything(),
    );
    await user.selectOptions(screen.getByLabelText("Container"), searchedContainer.id);
    expect(onSelect).toHaveBeenCalledWith(searchedContainer);
  });
});
