package com.demo.trucking.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "gate_windows")
public class GateWindow {
    @Id
    private String id;
    @Column(name = "location_code", nullable = false, length = 32)
    private String locationCode;
    @Column(name = "gate_code", nullable = false, length = 32)
    private String gateCode;
    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;
    @Column(name = "ends_at", nullable = false)
    private Instant endsAt;
    @Column(nullable = false)
    private int capacity;

    protected GateWindow() {
    }

    public GateWindow(String id, String locationCode, String gateCode, Instant startsAt,
                      Instant endsAt, int capacity) {
        this.id = id;
        this.locationCode = locationCode;
        this.gateCode = gateCode;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.capacity = capacity;
    }

    public String id() { return id; }
    public String locationCode() { return locationCode; }
    public String gateCode() { return gateCode; }
    public Instant startsAt() { return startsAt; }
    public Instant endsAt() { return endsAt; }
    public int capacity() { return capacity; }
}
