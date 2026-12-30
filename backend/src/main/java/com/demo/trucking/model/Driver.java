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
@Table(name = "drivers")
public class Driver {
    @Id
    private String id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "transporter_id", nullable = false)
    private Transporter transporter;
    @Column(nullable = false)
    private String name;
    @Column(nullable = false)
    private boolean available;
    @Column(name = "available_from", nullable = false)
    private Instant availableFrom;

    protected Driver() {
    }

    public Driver(String id, Transporter transporter, String name, boolean available, Instant availableFrom) {
        this.id = id;
        this.transporter = transporter;
        this.name = name;
        this.available = available;
        this.availableFrom = availableFrom;
    }

    public String id() { return id; }
    public Transporter transporter() { return transporter; }
    public String name() { return name; }
    public boolean available() { return available; }
    public Instant availableFrom() { return availableFrom; }
}
