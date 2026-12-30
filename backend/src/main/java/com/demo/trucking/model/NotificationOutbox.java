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
@Table(name = "notification_outbox")
public class NotificationOutbox {
    @Id
    private String id;
    @Column(name = "recipient_user_id", nullable = false, length = 36)
    private String recipientUserId;
    @Column(name = "recipient_email", nullable = false, length = 254)
    private String recipientEmail;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "container_id", nullable = false)
    private Container container;
    @Column(name = "container_number", nullable = false, length = 32)
    private String containerNumber;
    @Column(name = "shipment_reference", nullable = false, length = 64)
    private String shipmentReference;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private Milestone milestone;
    @Column(name = "eta_at")
    private Instant etaAt;
    @Column(length = 1000)
    private String note;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private NotificationDeliveryStatus status;
    @Column(nullable = false)
    private int attempts;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "next_attempt_at")
    private Instant nextAttemptAt;
    @Column(name = "sent_at")
    private Instant sentAt;
    @Column(name = "last_error", length = 255)
    private String lastError;

    protected NotificationOutbox() {
    }

    public NotificationOutbox(String id, String recipientUserId, String recipientEmail,
                              Container container, Milestone milestone, Instant etaAt, String note,
                              Instant createdAt) {
        this.id = id;
        this.recipientUserId = recipientUserId;
        this.recipientEmail = recipientEmail;
        this.container = container;
        this.containerNumber = container.getContainerNumber();
        this.shipmentReference = container.getShipmentReference();
        this.milestone = milestone;
        this.etaAt = etaAt;
        this.note = note;
        this.status = NotificationDeliveryStatus.PENDING;
        this.attempts = 0;
        this.createdAt = createdAt;
        this.nextAttemptAt = createdAt;
    }

    public String id() { return id; }
    public String recipientUserId() { return recipientUserId; }
    public String recipientEmail() { return recipientEmail; }
    public String containerNumber() { return containerNumber; }
    public String shipmentReference() { return shipmentReference; }
    public Milestone milestone() { return milestone; }
    public Instant etaAt() { return etaAt; }
    public String note() { return note; }
    public NotificationDeliveryStatus status() { return status; }
    public int attempts() { return attempts; }
    public Instant createdAt() { return createdAt; }
    public Instant nextAttemptAt() { return nextAttemptAt; }
    public Instant sentAt() { return sentAt; }
    public String lastError() { return lastError; }

    public void markSent(Instant at) {
        status = NotificationDeliveryStatus.SENT;
        sentAt = at;
        nextAttemptAt = null;
        lastError = null;
    }

    public void markAttemptFailure(Instant at, int maxAttempts, String summary) {
        attempts++;
        lastError = summary;
        if (attempts >= maxAttempts) {
            status = NotificationDeliveryStatus.FAILED;
            nextAttemptAt = null;
        } else {
            nextAttemptAt = at.plusSeconds(Math.min(3600L, 60L << (attempts - 1)));
        }
    }

    public void markConfigurationFailure(String summary) {
        status = NotificationDeliveryStatus.FAILED;
        nextAttemptAt = null;
        lastError = summary;
    }

    public void markCancelled() {
        status = NotificationDeliveryStatus.CANCELLED;
        nextAttemptAt = null;
        lastError = "Recipient is no longer eligible for email notifications.";
    }
}
