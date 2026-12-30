export const containerStatuses = [
  "READY_FOR_PICKUP",
  "AWAITING_RELEASE",
  "AT_CFS",
  "IN_TRANSIT",
  "DELIVERED",
  "EMPTY_RETURN_PENDING",
] as const;

export type ContainerStatus = (typeof containerStatuses)[number];
export type LocationType = "PORT" | "CFS" | "ICD" | "EMPTY_YARD";
export const equipmentTypes = ["STANDARD", "REEFER", "FLAT_RACK", "UNKNOWN"] as const;
export type EquipmentType = (typeof equipmentTypes)[number];
export type AppRole =
  | "ADMIN"
  | "DISPATCHER"
  | "FLEET_MANAGER"
  | "TRANSPORTER_OPERATOR"
  | "CUSTOMER_READ_ONLY";

export interface AuthUser {
  id: string;
  email: string;
  role: AppRole;
  transporterId: string | null;
  customerName: string | null;
}

export interface UserAccount extends AuthUser {
  enabled: boolean;
  createdAt: string;
}

export interface CreateUserRequest {
  email: string;
  password: string;
  role: AppRole;
  transporterId: string | null;
  customerName: string | null;
}

export interface CustomerShipment {
  containerNumber: string;
  shipmentReference: string;
  status: ContainerStatus;
  etaAt: string | null;
  etaUpdatedAt?: string | null;
  etaSource?: string | null;
}

export interface ContainerLocation {
  code: string;
  name: string;
  type: LocationType;
}

export interface ContainerStatusEvent {
  id: string;
  containerId: string;
  status: ContainerStatus;
  location: ContainerLocation;
  occurredAt: string;
  receivedAt: string;
  source: string;
  milestone?: Milestone;
  note?: string | null;
}

export type IntegrationSource = "ERP" | "PORT" | "CFS" | "ICD";

export interface MockStatusEventRequest {
  sourceSystem: IntegrationSource;
  sourceEventId: string;
  containerNumber: string;
  status: ContainerStatus;
  locationCode: string;
  locationName: string;
  locationType: LocationType;
  occurredAt: string;
}

export interface MockStatusEventResponse {
  event: ContainerStatusEvent;
  sourceEventId: string;
  duplicate: boolean;
  currentStateUpdated: boolean;
}

export interface ContainerRecord {
  id: string;
  containerNumber: string;
  shipmentReference: string;
  customerName: string;
  status: ContainerStatus;
  location: ContainerLocation;
  lastUpdatedAt: string;
  statusSource: string;
  dwellHours: number;
  etaAt: string | null;
  etaUpdatedAt?: string | null;
  etaSource?: string | null;
  equipmentType: EquipmentType;
  assignmentId: string | null;
}

export interface ContainerPage {
  content: ContainerRecord[];
  number: number;
  size: number;
  totalElements: number;
  totalPages: number;
  first: boolean;
  last: boolean;
}

export type Milestone = "RELEASED" | "DELAYED" | "IN_TRANSIT" | "DELIVERED";

export interface MilestoneRequest {
  milestone: Milestone;
  etaAt?: string | null;
  note?: string | null;
}

export interface CustomerNotificationPreferences {
  emailEnabled: boolean;
}

export interface NotificationDelivery {
  id: string;
  containerNumber: string;
  milestone: Milestone;
  status: "PENDING" | "FAILED" | "SENT" | "CANCELLED";
  attempts: number;
  createdAt: string;
  nextAttemptAt: string | null;
  sentAt: string | null;
  lastError: string | null;
}

export interface DashboardSummary {
  totalContainers: number;
  readyForPickup: number;
  awaitingRelease: number;
  inTransit: number;
  averageDwellHours: number;
}

export interface OperationsReport {
  generatedAt: string;
  totalContainers: number;
  containersByStatus: Partial<Record<ContainerStatus, number>>;
  dwell: {
    sampleSize: number;
    averageReportedHours: number;
  };
  transit: {
    completedTrips: number;
    averageHours: number | null;
  };
  transporterActivity: {
    transporterId: string;
    transporterName: string;
    confirmedAssignments: number;
    deliveredAssignments: number;
  }[];
  unavailableMetrics: {
    metric: string;
    reason: string;
  }[];
  dataNotes: string[];
}

export interface MatchRecommendation {
  truckId: string;
  vehicleRegistration: string;
  transporterName: string;
  driverId: string;
  driverName: string;
  currentLocation: string;
  distanceKm: number;
  equipmentType: EquipmentType;
  availableFrom: string;
  score: number;
  reasons: string[];
}

export interface AssignmentRequest {
  containerId: string;
  truckId: string;
  driverId: string;
  overrideReason: string | null;
}

export interface AssignmentResult {
  id: string;
  containerId: string;
  truckId: string;
  driverId: string;
  status: "CONFIRMED";
  createdAt: string;
}

export interface GateWindow {
  id: string;
  locationCode: string;
  gateCode: string;
  startsAt: string;
  endsAt: string;
  capacity: number;
  bookedCount: number;
  remainingCapacity: number;
}

export interface CreateGateWindowRequest {
  locationCode: string;
  gateCode: string;
  startsAt: string;
  endsAt: string;
  capacity: number;
}

export interface Appointment {
  id: string;
  assignmentId: string;
  containerId: string;
  containerNumber: string;
  transporterId: string;
  transporterName: string;
  gateWindowId: string;
  locationCode: string;
  gateCode: string;
  startsAt: string;
  endsAt: string;
  status: "BOOKED";
  bookedBy: string;
  bookedAt: string;
}

export interface CreateAppointmentRequest {
  assignmentId: string;
  gateWindowId: string;
}

export interface Transporter {
  id: string;
  name: string;
  createdAt: string;
}

export interface Vehicle {
  id: string;
  transporterId: string;
  vehicleRegistration: string;
  currentLocation: string;
  distanceKm: number;
  equipmentType: EquipmentType;
  available: boolean;
  availableFrom: string;
}

export interface VehicleRequest {
  vehicleRegistration: string;
  currentLocation: string;
  distanceKm: number;
  equipmentType: EquipmentType;
  available: boolean;
  availableFrom: string;
}

export interface Driver {
  id: string;
  transporterId: string;
  name: string;
  available: boolean;
  availableFrom: string;
}

export interface DriverRequest {
  name: string;
  available: boolean;
  availableFrom: string;
}
