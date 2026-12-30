package com.demo.trucking.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "assignments")
public class Assignment {
    @Id
    private String id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "container_id", nullable = false, unique = true)
    private Container container;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "truck_id", nullable = false, unique = true)
    private Truck truck;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "driver_id", nullable = false, unique = true)
    private Driver driver;
    @Column(nullable = false)
    private String status;
    @Column(name = "override_reason", columnDefinition = "VARCHAR")
    private String overrideReason;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Assignment() {
    }

    public Assignment(String id, Container container, Truck truck, Driver driver, String status,
                      String overrideReason, Instant createdAt) {
        this.id = id;
        this.container = container;
        this.truck = truck;
        this.driver = driver;
        this.status = status;
        this.overrideReason = overrideReason;
        this.createdAt = createdAt;
    }

    public String id() { return id; }
    public String containerId() { return container.getId(); }
    public String containerNumber() { return container.getContainerNumber(); }
    public String truckId() { return truck.id(); }
    public String driverId() { return driver.id(); }
    public String truckTransporterId() { return truck.transporter().id(); }
    public String truckTransporterName() { return truck.transporterName(); }
    public ContainerStatus containerStatus() { return container.getStatus(); }
    public String status() { return status; }
    public String overrideReason() { return overrideReason; }
    public Instant createdAt() { return createdAt; }
}
