package com.demo.trucking.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Locale;

@Entity
@Table(name = "trucks")
public class Truck {
    @Id
    private String id;
    @Column(name = "vehicle_registration", nullable = false)
    private String vehicleRegistration;
    @Column(name = "vehicle_registration_key", nullable = false, unique = true)
    private String vehicleRegistrationKey;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "transporter_id", nullable = false)
    private Transporter transporter;
    @Column(name = "current_location", nullable = false)
    private String currentLocation;
    @Column(name = "distance_km", nullable = false)
    private double distanceKm;
    @Enumerated(EnumType.STRING)
    @Column(name = "equipment_type", nullable = false)
    private EquipmentType equipmentType;
    @Column(nullable = false)
    private boolean available;
    @Column(name = "available_from", nullable = false)
    private Instant availableFrom;

    protected Truck() {
    }

    public Truck(String id, String vehicleRegistration, Transporter transporter, String currentLocation,
                 double distanceKm, EquipmentType equipmentType, boolean available, Instant availableFrom) {
        this.id = id;
        this.vehicleRegistration = vehicleRegistration;
        this.vehicleRegistrationKey = vehicleRegistration.toLowerCase(Locale.ROOT);
        this.transporter = transporter;
        this.currentLocation = currentLocation;
        this.distanceKm = distanceKm;
        this.equipmentType = equipmentType;
        this.available = available;
        this.availableFrom = availableFrom;
    }

    public String id() { return id; }
    public String vehicleRegistration() { return vehicleRegistration; }
    public Transporter transporter() { return transporter; }
    public String transporterName() { return transporter.name(); }
    public String currentLocation() { return currentLocation; }
    public double distanceKm() { return distanceKm; }
    public EquipmentType equipmentType() { return equipmentType; }
    public boolean available() { return available; }
    public Instant availableFrom() { return availableFrom; }
}
