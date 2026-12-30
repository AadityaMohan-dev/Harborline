package com.demo.trucking.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "container_status_events")
public class ContainerStatusEvent {
    @Id
    private String id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "container_id", nullable = false)
    private Container container;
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
    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;
    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;
    @Column(nullable = false)
    private String source;
    @Enumerated(EnumType.STRING)
    @Column(name = "milestone", length = 32)
    private Milestone milestone;
    @Column(length = 1000)
    private String note;
    @Column(name = "actor_role", length = 32)
    private String actorRole;
    @Column(name = "source_event_id", length = 128)
    private String sourceEventId;

    protected ContainerStatusEvent() {
    }

    public ContainerStatusEvent(String id, Container container, ContainerStatus status, Location location,
                                Instant occurredAt, Instant receivedAt, String source) {
        this.id = id;
        this.container = container;
        this.status = status;
        this.locationCode = location.code();
        this.locationName = location.name();
        this.locationType = location.type();
        this.occurredAt = occurredAt;
        this.receivedAt = receivedAt;
        this.source = source;
    }

    public ContainerStatusEvent(String id, Container container, ContainerStatus status, Location location,
                                Instant occurredAt, Instant receivedAt, String source, Milestone milestone,
                                String note, String actorRole) {
        this(id, container, status, location, occurredAt, receivedAt, source);
        this.milestone = milestone;
        this.note = note;
        this.actorRole = actorRole;
    }

    public ContainerStatusEvent(String id, Container container, ContainerStatus status, Location location,
                                Instant occurredAt, Instant receivedAt, String source, String sourceEventId) {
        this(id, container, status, location, occurredAt, receivedAt, source);
        this.sourceEventId = sourceEventId;
    }

    public String id() { return id; }
    public String containerId() { return container.getId(); }
    public ContainerStatus status() { return status; }
    public Location location() { return new Location(locationCode, locationName, locationType); }
    public Instant occurredAt() { return occurredAt; }
    public Instant receivedAt() { return receivedAt; }
    public String source() { return source; }
    public Milestone milestone() { return milestone; }
    public String note() { return note; }
    public String actorRole() { return actorRole; }
    public String sourceEventId() { return sourceEventId; }
}
