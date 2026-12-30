import type {
  AssignmentRequest,
  AssignmentResult,
  Appointment,
  AuthUser,
  ContainerRecord,
  ContainerPage,
  ContainerStatus,
  ContainerStatusEvent,
  CreateAppointmentRequest,
  CreateGateWindowRequest,
  CreateUserRequest,
  CustomerNotificationPreferences,
  CustomerShipment,
  DashboardSummary,
  Driver,
  DriverRequest,
  GateWindow,
  MatchRecommendation,
  MockStatusEventRequest,
  MockStatusEventResponse,
  MilestoneRequest,
  NotificationDelivery,
  OperationsReport,
  Transporter,
  UserAccount,
  Vehicle,
  VehicleRequest,
} from "./types";

export class ApiError extends Error {
  status: number;

  constructor(message: string, status: number) {
    super(message);
    this.name = "ApiError";
    this.status = status;
  }
}

export const sessionExpiredEvent = "harborline:session-expired";
let csrfToken: string | null = null;
const GET_CACHE_TTL_MS = 20_000;
const GET_CACHE_MAX_ENTRIES = 100;
const getCache = new Map<string, { expiresAt: number; value: unknown }>();

export function clearApiCache(): void {
  getCache.clear();
}

async function fetchCsrfToken(): Promise<string> {
  let response: Response;
  try {
    response = await fetch("/api/v1/auth/csrf", {
      headers: { Accept: "application/json" },
      credentials: "same-origin",
    });
  } catch {
    throw new ApiError("The operations service could not be reached. Check the backend connection and try again.", 0);
  }
  const body: unknown = await response.json().catch(() => null);
  if (!response.ok || typeof body !== "object" || body === null || !("token" in body)
      || typeof body.token !== "string") {
    throw new ApiError("Could not establish a secure session. Please try again.", response.status);
  }
  csrfToken = body.token;
  return csrfToken;
}

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  let response: Response;
  const method = (init?.method ?? "GET").toUpperCase();
  const signal = init?.signal;
  const cacheable = method === "GET" && !path.startsWith("/auth/");
  if (cacheable && signal?.aborted) {
    throw new DOMException("The request was aborted.", "AbortError");
  }
  if (cacheable) {
    const cached = getCache.get(path);
    if (cached && cached.expiresAt > Date.now()) {
      getCache.delete(path);
      getCache.set(path, cached);
      return cached.value as T;
    }
    if (cached) getCache.delete(path);
  }
  const token = ["GET", "HEAD", "OPTIONS"].includes(method) ? null : await fetchCsrfToken();
  try {
    response = await fetch(`/api/v1${path}`, {
      ...init,
      credentials: "same-origin",
      headers: {
        Accept: "application/json",
        ...(init?.body ? { "Content-Type": "application/json" } : {}),
        ...(token ? { "X-XSRF-TOKEN": token } : {}),
        ...init?.headers,
      },
    });
  } catch {
    throw new ApiError("The operations service could not be reached. Check the backend connection and try again.", 0);
  }

  const body: unknown = await response.json().catch(() => null);
  if (!response.ok) {
    if (response.status === 401 && path !== "/auth/me") {
      clearApiCache();
      window.dispatchEvent(new Event(sessionExpiredEvent));
    }
    const message =
      typeof body === "object" && body !== null && "message" in body && typeof body.message === "string"
        ? body.message
        : `The request failed (${response.status}). Please try again.`;
    throw new ApiError(message, response.status);
  }
  if (method !== "GET") {
    clearApiCache();
  } else if (cacheable && !signal?.aborted) {
    if (getCache.size >= GET_CACHE_MAX_ENTRIES) {
      const oldestKey = getCache.keys().next().value;
      if (oldestKey !== undefined) getCache.delete(oldestKey);
    }
    getCache.set(path, { expiresAt: Date.now() + GET_CACHE_TTL_MS, value: body });
  }
  return body as T;
}

export const api = {
  getCurrentUser: (signal?: AbortSignal) =>
    request<AuthUser>("/auth/me", { signal }),

  login: async (email: string, password: string): Promise<AuthUser> => {
    clearApiCache();
    const token = await fetchCsrfToken();
    let response: Response;
    try {
      response = await fetch("/api/v1/auth/login", {
        method: "POST",
        credentials: "same-origin",
        headers: {
          Accept: "application/json",
          "Content-Type": "application/x-www-form-urlencoded",
          "X-XSRF-TOKEN": token,
        },
        body: new URLSearchParams({ email, password }),
      });
    } catch {
      throw new ApiError("The operations service could not be reached. Check the backend connection and try again.", 0);
    }
    const body: unknown = await response.json().catch(() => null);
    if (!response.ok) {
      const message =
        typeof body === "object" && body !== null && "message" in body && typeof body.message === "string"
          ? body.message
          : `Sign-in failed (${response.status}). Please try again.`;
      throw new ApiError(message, response.status);
    }
    csrfToken = null;
    clearApiCache();
    return body as AuthUser;
  },

  logout: async () => {
    await request<void>("/auth/logout", { method: "POST" });
    csrfToken = null;
    clearApiCache();
  },

  listUsers: (signal?: AbortSignal) =>
    request<UserAccount[]>("/admin/users", { signal }),

  createUser: (user: CreateUserRequest) =>
    request<UserAccount>("/admin/users", { method: "POST", body: JSON.stringify(user) }),

  disableUser: (userId: string) =>
    request<void>(`/admin/users/${encodeURIComponent(userId)}/disable`, { method: "POST" }),

  getCustomerShipments: (signal?: AbortSignal) =>
    request<CustomerShipment[]>("/customer/shipments", { signal }),

  getCustomerNotificationPreferences: (signal?: AbortSignal) =>
    request<CustomerNotificationPreferences>("/customer/notification-preferences", { signal }),

  updateCustomerNotificationPreferences: (preferences: CustomerNotificationPreferences) =>
    request<CustomerNotificationPreferences>("/customer/notification-preferences", {
      method: "PUT",
      body: JSON.stringify(preferences),
    }),

  createContainerMilestone: (containerId: string, milestone: MilestoneRequest) =>
    request<ContainerStatusEvent>(`/containers/${encodeURIComponent(containerId)}/milestones`, {
      method: "POST",
      body: JSON.stringify(milestone),
    }),

  getNotificationDeliveries: (signal?: AbortSignal) =>
    request<NotificationDelivery[]>("/admin/notification-deliveries", { signal }),

  getSummary: (signal?: AbortSignal) =>
    request<DashboardSummary>("/dashboard/summary", { signal }),

  getOperationsReport: (signal?: AbortSignal) =>
    request<OperationsReport>("/reports/operations", { signal }),

  ingestMockStatusEvent: (event: MockStatusEventRequest) =>
    request<MockStatusEventResponse>("/integrations/mock/status-events", {
      method: "POST",
      body: JSON.stringify(event),
    }),

  getContainerPage: (
    filters: { query?: string; status?: ContainerStatus },
    page: number,
    size: number,
    signal?: AbortSignal,
  ) => {
    const params = new URLSearchParams();
    if (filters.query?.trim()) params.set("query", filters.query.trim());
    if (filters.status) params.set("status", filters.status);
    params.set("page", String(page));
    params.set("size", String(size));
    return request<ContainerPage>(`/containers?${params.toString()}`, { signal });
  },

  getContainer: (containerId: string, signal?: AbortSignal) =>
    request<ContainerRecord>(`/containers/${encodeURIComponent(containerId)}`, { signal }),

  getContainerEvents: (containerId: string, signal?: AbortSignal) =>
    request<ContainerStatusEvent[]>(`/containers/${encodeURIComponent(containerId)}/events`, { signal }),

  getMatches: (containerId: string, signal?: AbortSignal) =>
    request<MatchRecommendation[]>(`/containers/${encodeURIComponent(containerId)}/matches`, { signal }),

  createAssignment: (assignment: AssignmentRequest) =>
    request<AssignmentResult>("/assignments", {
      method: "POST",
      body: JSON.stringify(assignment),
    }),

  getGateWindows: (signal?: AbortSignal) =>
    request<GateWindow[]>("/gate-windows", { signal }),

  createGateWindow: (window: CreateGateWindowRequest) =>
    request<GateWindow>("/gate-windows", { method: "POST", body: JSON.stringify(window) }),

  getAppointments: (signal?: AbortSignal) =>
    request<Appointment[]>("/appointments", { signal }),

  createAppointment: (appointment: CreateAppointmentRequest) =>
    request<Appointment>("/appointments", { method: "POST", body: JSON.stringify(appointment) }),

  cancelAppointment: (appointmentId: string) =>
    request<void>(`/appointments/${encodeURIComponent(appointmentId)}`, { method: "DELETE" }),

  getTransporters: (signal?: AbortSignal) =>
    request<Transporter[]>("/transporters", { signal }),

  createTransporter: (name: string) =>
    request<Transporter>("/transporters", {
      method: "POST",
      body: JSON.stringify({ name }),
    }),

  getVehicles: (transporterId: string, signal?: AbortSignal) =>
    request<Vehicle[]>(`/transporters/${encodeURIComponent(transporterId)}/vehicles`, { signal }),

  createVehicle: (transporterId: string, vehicle: VehicleRequest) =>
    request<Vehicle>(`/transporters/${encodeURIComponent(transporterId)}/vehicles`, {
      method: "POST",
      body: JSON.stringify(vehicle),
    }),

  getDrivers: (transporterId: string, signal?: AbortSignal) =>
    request<Driver[]>(`/transporters/${encodeURIComponent(transporterId)}/drivers`, { signal }),

  createDriver: (transporterId: string, driver: DriverRequest) =>
    request<Driver>(`/transporters/${encodeURIComponent(transporterId)}/drivers`, {
      method: "POST",
      body: JSON.stringify(driver),
    }),
};
