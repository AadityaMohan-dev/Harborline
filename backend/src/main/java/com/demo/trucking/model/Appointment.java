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
@Table(name = "appointments")
public class Appointment {
    @Id
    private String id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assignment_id", nullable = false)
    private Assignment assignment;
    @Column(name = "active_assignment_id", unique = true)
    private String activeAssignmentId;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "gate_window_id", nullable = false)
    private GateWindow gateWindow;
    @Column(nullable = false)
    private String status;
    @Column(name = "booked_by", nullable = false)
    private String bookedBy;
    @Column(name = "booked_at", nullable = false)
    private Instant bookedAt;
    @Column(name = "cancelled_by")
    private String cancelledBy;
    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    protected Appointment() {
    }

    public Appointment(String id, Assignment assignment, GateWindow gateWindow,
                       String bookedBy, Instant bookedAt) {
        this.id = id;
        this.assignment = assignment;
        this.activeAssignmentId = assignment.id();
        this.gateWindow = gateWindow;
        this.status = "BOOKED";
        this.bookedBy = bookedBy;
        this.bookedAt = bookedAt;
    }

    public String id() { return id; }
    public Assignment assignment() { return assignment; }
    public GateWindow gateWindow() { return gateWindow; }
    public String status() { return status; }
    public String bookedBy() { return bookedBy; }
    public Instant bookedAt() { return bookedAt; }
    public String cancelledBy() { return cancelledBy; }
    public Instant cancelledAt() { return cancelledAt; }

    public void cancel(String actor, Instant at) {
        status = "CANCELLED";
        activeAssignmentId = null;
        cancelledBy = actor;
        cancelledAt = at;
    }
}
