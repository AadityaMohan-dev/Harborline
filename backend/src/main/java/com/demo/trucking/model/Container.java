package com.demo.trucking.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.Instant;

@Entity
@Table(name = "containers")
public class Container {
    @Id
    private String id;
    @Column(name = "container_number", nullable = false, unique = true)
    private String containerNumber;
    @Column(name = "shipment_reference", nullable = false)
    private String shipmentReference;
    @Column(name = "customer_name", nullable = false)
    private String customerName;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ContainerStatus status;
    @Column(name = "location_code", nullable = false)
    private String locationCode;
    @Column(name = "location_name", nullable = false)
    private String locationName;
    @Enumerated(EnumType.STRING)
    @Column(name = "location_type", nullable = false)
    private LocationType locationType;
    @Column(name = "last_updated_at", nullable = false)
    private Instant lastUpdatedAt;
    @Column(name = "status_source", nullable = false)
    private String statusSource;
    @Column(name = "dwell_hours", nullable = false)
    private double dwellHours;
    @Column(name = "eta_at")
    private Instant etaAt;
    @Column(name = "eta_updated_at")
    private Instant etaUpdatedAt;
    @Column(name = "eta_source", length = 32)
    private String etaSource;
    @Enumerated(EnumType.STRING)
    @Column(name = "equipment_type", nullable = false)
    private EquipmentType equipmentType;
    @Transient
    private String assignmentId;

    protected Container() {
    }

    public Container(String id, String containerNumber, String shipmentReference, String customerName,
                     ContainerStatus status, Location location, Instant lastUpdatedAt, String statusSource,
                     double dwellHours, Instant etaAt, EquipmentType equipmentType) {
        this.id = id;
        this.containerNumber = containerNumber;
        this.shipmentReference = shipmentReference;
        this.customerName = customerName;
        this.status = status;
        setLocation(location);
        this.lastUpdatedAt = lastUpdatedAt;
        this.statusSource = statusSource;
        this.dwellHours = dwellHours;
        this.etaAt = etaAt;
        this.equipmentType = equipmentType;
    }

    public String getId() { return id; }
    public String getContainerNumber() { return containerNumber; }
    public String getShipmentReference() { return shipmentReference; }
    public String getCustomerName() { return customerName; }
    public ContainerStatus getStatus() { return status; }
    public Location getLocation() { return new Location(locationCode, locationName, locationType); }
    public Instant getLastUpdatedAt() { return lastUpdatedAt; }
    public String getStatusSource() { return statusSource; }
    public double getDwellHours() { return dwellHours; }
    public Instant getEtaAt() { return etaAt; }
    public Instant getEtaUpdatedAt() { return etaUpdatedAt; }
    public String getEtaSource() { return etaSource; }
    public void updateEta(Instant etaAt, Instant updatedAt, String source) {
        this.etaAt = etaAt;
        this.etaUpdatedAt = updatedAt;
        this.etaSource = source;
    }
    public EquipmentType getEquipmentType() { return equipmentType; }
    public String getAssignmentId() { return assignmentId; }
    public void setAssignmentId(String assignmentId) { this.assignmentId = assignmentId; }
    public void updateMilestoneStatus(ContainerStatus status, Instant updatedAt, String source) {
        this.status = status;
        this.lastUpdatedAt = updatedAt;
        this.statusSource = source;
    }

    public void updateExternalStatus(ContainerStatus status, Location location, Instant updatedAt, String source) {
        this.status = status;
        setLocation(location);
        this.lastUpdatedAt = updatedAt;
        this.statusSource = source;
    }

    private void setLocation(Location location) {
        this.locationCode = location.code();
        this.locationName = location.name();
        this.locationType = location.type();
    }
}
