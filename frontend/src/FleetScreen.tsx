import { useEffect, useState } from "react";
import type { FormEvent } from "react";
import { api } from "./api";
import { formatDateTime } from "./format";
import { equipmentTypes } from "./types";
import type { Driver, DriverRequest, EquipmentType, Transporter, Vehicle, VehicleRequest } from "./types";

function FleetError({ message, onRetry }: { message: string; onRetry: () => void }) {
  return (
    <div className="notice notice-error" role="alert">
      <span>{message}</span>
      <button className="text-button" type="button" onClick={onRetry}>Try again</button>
    </div>
  );
}

function Availability({ available, availableFrom }: { available: boolean; availableFrom: string }) {
  return (
    <span className={available ? "fleet-available" : "fleet-unavailable"}>
      {available ? "Available" : "Unavailable"} · {formatDateTime(availableFrom)}
    </span>
  );
}

function toUtcIso(value: string): string {
  return new Date(value).toISOString();
}

export default function FleetScreen({
  reloadVersion,
  allowTransporterCreation = true,
}: {
  reloadVersion: number;
  allowTransporterCreation?: boolean;
}) {
  const [transporters, setTransporters] = useState<Transporter[]>([]);
  const [selectedId, setSelectedId] = useState("");
  const [transportersLoading, setTransportersLoading] = useState(true);
  const [transportersError, setTransportersError] = useState<string | null>(null);
  const [transportersRetry, setTransportersRetry] = useState(0);
  const [transporterName, setTransporterName] = useState("");
  const [transporterSaving, setTransporterSaving] = useState(false);
  const [transporterSaveError, setTransporterSaveError] = useState<string | null>(null);
  const [vehicles, setVehicles] = useState<Vehicle[]>([]);
  const [drivers, setDrivers] = useState<Driver[]>([]);
  const [vehiclesLoading, setVehiclesLoading] = useState(false);
  const [driversLoading, setDriversLoading] = useState(false);
  const [vehiclesError, setVehiclesError] = useState<string | null>(null);
  const [driversError, setDriversError] = useState<string | null>(null);
  const [vehiclesRetry, setVehiclesRetry] = useState(0);
  const [driversRetry, setDriversRetry] = useState(0);
  const [vehicleSaving, setVehicleSaving] = useState(false);
  const [driverSaving, setDriverSaving] = useState(false);
  const [vehicleSaveError, setVehicleSaveError] = useState<string | null>(null);
  const [driverSaveError, setDriverSaveError] = useState<string | null>(null);
  const [vehicleForm, setVehicleForm] = useState({
    vehicleRegistration: "",
    currentLocation: "",
    distanceKm: "",
    equipmentType: "" as EquipmentType | "",
    available: true,
    availableFrom: "",
  });
  const [driverForm, setDriverForm] = useState({
    name: "",
    available: true,
    availableFrom: "",
  });

  useEffect(() => {
    const controller = new AbortController();
    setTransportersLoading(true);
    setTransportersError(null);
    api.getTransporters(controller.signal)
      .then((records) => {
        setTransporters(records);
        setSelectedId((current) => records.some((record) => record.id === current) ? current : records[0]?.id ?? "");
      })
      .catch((error: unknown) => {
        if (!controller.signal.aborted) {
          setTransporters([]);
          setTransportersError(error instanceof Error ? error.message : "Could not load transporters.");
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setTransportersLoading(false);
      });
    return () => controller.abort();
  }, [reloadVersion, transportersRetry]);

  useEffect(() => {
    if (!selectedId) {
      setVehicles([]);
      setDrivers([]);
      setVehiclesError(null);
      setDriversError(null);
      setVehiclesLoading(false);
      setDriversLoading(false);
      return;
    }

    const controller = new AbortController();
    setVehicles([]);
    setDrivers([]);
    setVehiclesLoading(true);
    setDriversLoading(true);
    setVehiclesError(null);
    setDriversError(null);
    api.getVehicles(selectedId, controller.signal)
      .then(setVehicles)
      .catch((error: unknown) => {
        if (!controller.signal.aborted) {
          setVehicles([]);
          setVehiclesError(error instanceof Error ? error.message : "Could not load vehicles.");
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setVehiclesLoading(false);
      });
    api.getDrivers(selectedId, controller.signal)
      .then(setDrivers)
      .catch((error: unknown) => {
        if (!controller.signal.aborted) {
          setDrivers([]);
          setDriversError(error instanceof Error ? error.message : "Could not load drivers.");
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setDriversLoading(false);
      });
    return () => controller.abort();
  }, [selectedId, reloadVersion, vehiclesRetry, driversRetry]);

  async function submitTransporter() {
    const name = transporterName.trim();
    if (!name || transporterSaving) return;
    setTransporterSaving(true);
    setTransporterSaveError(null);
    try {
      const created = await api.createTransporter(name);
      setTransporters((current) => [...current.filter((record) => record.id !== created.id), created]);
      setSelectedId(created.id);
      setTransportersError(null);
      setTransporterName("");
    } catch (error) {
      setTransporterSaveError(error instanceof Error ? error.message : "Could not create transporter.");
    } finally {
      setTransporterSaving(false);
    }
  }

  async function submitVehicle(payload: VehicleRequest) {
    if (!selectedId || vehicleSaving || vehiclesLoading) return;
    setVehicleSaving(true);
    setVehicleSaveError(null);
    try {
      const created = await api.createVehicle(selectedId, payload);
      setVehicles((current) => [...current, created]);
      setVehiclesError(null);
      setVehicleForm((current) => ({ ...current, vehicleRegistration: "", currentLocation: "", distanceKm: "", equipmentType: "", availableFrom: "" }));
    } catch (error) {
      setVehicleSaveError(error instanceof Error ? error.message : "Could not add vehicle.");
    } finally {
      setVehicleSaving(false);
    }
  }

  async function submitDriver(payload: DriverRequest) {
    if (!selectedId || driverSaving || driversLoading) return;
    setDriverSaving(true);
    setDriverSaveError(null);
    try {
      const created = await api.createDriver(selectedId, payload);
      setDrivers((current) => [...current, created]);
      setDriversError(null);
      setDriverForm({ name: "", available: true, availableFrom: "" });
    } catch (error) {
      setDriverSaveError(error instanceof Error ? error.message : "Could not add driver.");
    } finally {
      setDriverSaving(false);
    }
  }

  function handleVehicleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const equipmentType = equipmentTypes.find((value) => value === vehicleForm.equipmentType);
    if (!equipmentType) return;
    void submitVehicle({
      vehicleRegistration: vehicleForm.vehicleRegistration.trim(),
      currentLocation: vehicleForm.currentLocation.trim(),
      distanceKm: Number(vehicleForm.distanceKm),
      equipmentType,
      available: vehicleForm.available,
      availableFrom: toUtcIso(vehicleForm.availableFrom),
    });
  }

  function handleDriverSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    void submitDriver({
      name: driverForm.name.trim(),
      available: driverForm.available,
      availableFrom: toUtcIso(driverForm.availableFrom),
    });
  }

  const selectedTransporter = transporters.find((record) => record.id === selectedId);

  return (
    <div className="fleet-screen">
      <section className="page-heading">
        <div>
          <p className="eyebrow">FLEET MANAGEMENT</p>
          <h1>Transporters &amp; fleet</h1>
          <p className="page-subtitle">Create a transporter, then register its vehicles and drivers.</p>
        </div>
      </section>

      <section className="panel fleet-transporter-panel" aria-labelledby="transporter-title">
        <div className="panel-heading">
          <div>
            <div className="panel-title-row"><h2 id="transporter-title">Transporter</h2></div>
            <p>Select an existing transporter or create a new one.</p>
          </div>
        </div>
        <div className="fleet-transporter-controls">
          <div className="fleet-select-control">
            <label htmlFor="transporter-select">Selected transporter</label>
            {transportersLoading ? (
              <div className="small-empty" role="status">Loading transporters…</div>
            ) : transportersError ? (
              <FleetError message={transportersError} onRetry={() => setTransportersRetry((version) => version + 1)} />
            ) : transporters.length === 0 ? (
              <div className="small-empty">No transporters yet. Create one to start building a fleet.</div>
            ) : (
              <select id="transporter-select" value={selectedId} onChange={(event) => setSelectedId(event.target.value)}>
                {transporters.map((transporter) => (
                  <option key={transporter.id} value={transporter.id}>{transporter.name}</option>
                ))}
              </select>
            )}
          </div>
          {allowTransporterCreation && (
          <form id="transporter-create-form" className="fleet-create-transporter" onSubmit={(event) => { event.preventDefault(); void submitTransporter(); }}>
            <label htmlFor="transporter-name">New transporter name</label>
            <div className="fleet-inline-form">
              <input
                id="transporter-name"
                value={transporterName}
                onChange={(event) => setTransporterName(event.target.value)}
                placeholder="e.g. Coastal Haulage"
                required
                maxLength={128}
              />
              <button className="button button-primary" type="submit" disabled={transporterSaving || !transporterName.trim()}>
                {transporterSaving ? "Creating…" : "Create transporter"}
              </button>
            </div>
            {transporterSaveError && (
              <FleetError message={transporterSaveError} onRetry={() => (document.getElementById("transporter-create-form") as HTMLFormElement | null)?.requestSubmit()} />
            )}
          </form>
          )}
        </div>
      </section>

      {selectedTransporter ? (
        <section className="fleet-records-grid" aria-label={`Fleet records for ${selectedTransporter.name}`}>
          <section className="panel fleet-record-panel" aria-labelledby="vehicle-title">
            <div className="panel-heading">
              <div><h2 id="vehicle-title">Vehicles</h2><p>{selectedTransporter.name} vehicle records</p></div>
              <span className="count-badge">{vehicles.length} {vehicles.length === 1 ? "vehicle" : "vehicles"}</span>
            </div>
            <form id="vehicle-create-form" className="fleet-form" onSubmit={handleVehicleSubmit}>
              <label htmlFor="vehicle-registration">Vehicle registration</label>
              <input id="vehicle-registration" value={vehicleForm.vehicleRegistration} onChange={(event) => setVehicleForm({ ...vehicleForm, vehicleRegistration: event.target.value })} required maxLength={32} />
              <label htmlFor="vehicle-location">Current location</label>
              <input id="vehicle-location" value={vehicleForm.currentLocation} onChange={(event) => setVehicleForm({ ...vehicleForm, currentLocation: event.target.value })} required maxLength={32} />
              <label htmlFor="vehicle-distance">Distance (km)</label>
              <input id="vehicle-distance" type="number" min="0" step="any" value={vehicleForm.distanceKm} onChange={(event) => setVehicleForm({ ...vehicleForm, distanceKm: event.target.value })} required />
              <label htmlFor="vehicle-equipment">Equipment type</label>
              <select
                id="vehicle-equipment"
                value={vehicleForm.equipmentType}
                onChange={(event) => {
                  const value = event.target.value;
                  setVehicleForm({
                    ...vehicleForm,
                    equipmentType: equipmentTypes.find((equipmentType) => equipmentType === value) ?? "",
                  });
                }}
                required
              >
                <option value="">Select equipment type</option>
                {equipmentTypes.map((equipmentType) => (
                  <option key={equipmentType} value={equipmentType}>{equipmentType.replace("_", " ")}</option>
                ))}
              </select>
              <label className="fleet-checkbox" htmlFor="vehicle-available">
                <input id="vehicle-available" type="checkbox" checked={vehicleForm.available} onChange={(event) => setVehicleForm({ ...vehicleForm, available: event.target.checked })} />
                Vehicle available
              </label>
              <label htmlFor="vehicle-available-from">Vehicle available from</label>
              <input id="vehicle-available-from" type="datetime-local" value={vehicleForm.availableFrom} onChange={(event) => setVehicleForm({ ...vehicleForm, availableFrom: event.target.value })} required />
              {vehicleSaveError && <FleetError message={vehicleSaveError} onRetry={() => (document.getElementById("vehicle-create-form") as HTMLFormElement | null)?.requestSubmit()} />}
              <button className="button button-primary" type="submit" disabled={vehicleSaving || vehiclesLoading}>
                {vehicleSaving ? "Adding vehicle…" : "Add vehicle"}
              </button>
            </form>
            <div className="fleet-record-list" aria-label="Vehicle records">
              {vehiclesError ? <FleetError message={vehiclesError} onRetry={() => setVehiclesRetry((version) => version + 1)} /> : vehiclesLoading ? (
                <div className="small-empty" role="status">Loading vehicles…</div>
              ) : vehicles.length === 0 ? (
                <div className="small-empty">No vehicles registered for this transporter.</div>
              ) : vehicles.map((vehicle) => (
                <article className="fleet-record" key={vehicle.id}>
                  <div className="fleet-record-heading"><strong>{vehicle.vehicleRegistration}</strong><Availability available={vehicle.available} availableFrom={vehicle.availableFrom} /></div>
                  <span>{vehicle.currentLocation} · {vehicle.distanceKm} km · {vehicle.equipmentType}</span>
                </article>
              ))}
            </div>
          </section>

          <section className="panel fleet-record-panel" aria-labelledby="driver-title">
            <div className="panel-heading">
              <div><h2 id="driver-title">Drivers</h2><p>{selectedTransporter.name} driver records</p></div>
              <span className="count-badge">{drivers.length} {drivers.length === 1 ? "driver" : "drivers"}</span>
            </div>
            <form id="driver-create-form" className="fleet-form" onSubmit={handleDriverSubmit}>
              <label htmlFor="driver-name">Driver name</label>
              <input id="driver-name" value={driverForm.name} onChange={(event) => setDriverForm({ ...driverForm, name: event.target.value })} required maxLength={128} />
              <label className="fleet-checkbox" htmlFor="driver-available">
                <input id="driver-available" type="checkbox" checked={driverForm.available} onChange={(event) => setDriverForm({ ...driverForm, available: event.target.checked })} />
                Driver available
              </label>
              <label htmlFor="driver-available-from">Driver available from</label>
              <input id="driver-available-from" type="datetime-local" value={driverForm.availableFrom} onChange={(event) => setDriverForm({ ...driverForm, availableFrom: event.target.value })} required />
              {driverSaveError && <FleetError message={driverSaveError} onRetry={() => (document.getElementById("driver-create-form") as HTMLFormElement | null)?.requestSubmit()} />}
              <button className="button button-primary" type="submit" disabled={driverSaving || driversLoading}>
                {driverSaving ? "Adding driver…" : "Add driver"}
              </button>
            </form>
            <div className="fleet-record-list" aria-label="Driver records">
              {driversError ? <FleetError message={driversError} onRetry={() => setDriversRetry((version) => version + 1)} /> : driversLoading ? (
                <div className="small-empty" role="status">Loading drivers…</div>
              ) : drivers.length === 0 ? (
                <div className="small-empty">No drivers registered for this transporter.</div>
              ) : drivers.map((driver) => (
                <article className="fleet-record" key={driver.id}>
                  <div className="fleet-record-heading"><strong>{driver.name}</strong><Availability available={driver.available} availableFrom={driver.availableFrom} /></div>
                </article>
              ))}
            </div>
          </section>
        </section>
      ) : !transportersLoading && !transportersError ? (
        <div className="fleet-start-state"><strong>Start a transporter fleet</strong><span>Create a transporter above to add vehicles and drivers.</span></div>
      ) : null}
    </div>
  );
}
