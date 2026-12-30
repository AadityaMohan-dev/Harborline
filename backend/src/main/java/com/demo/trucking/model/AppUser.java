package com.demo.trucking.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "app_users")
public class AppUser {
    @Id
    private String id;
    @Column(nullable = false, length = 254)
    private String email;
    @Column(name = "email_key", nullable = false, unique = true, length = 254)
    private String emailKey;
    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private Role role;
    @Column(name = "transporter_id", length = 64)
    private String transporterId;
    @Column(name = "customer_name", length = 128)
    private String customerName;
    @Column(nullable = false)
    private boolean enabled;
    @Column(name = "email_enabled", nullable = false)
    private boolean emailEnabled;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected AppUser() {
    }

    public AppUser(String id, String email, String emailKey, String passwordHash, Role role,
                   String transporterId, String customerName, boolean enabled, Instant createdAt) {
        this.id = id;
        this.email = email;
        this.emailKey = emailKey;
        this.passwordHash = passwordHash;
        this.role = role;
        this.transporterId = transporterId;
        this.customerName = customerName;
        this.enabled = enabled;
        this.createdAt = createdAt;
    }

    public String id() { return id; }
    public String email() { return email; }
    public String emailKey() { return emailKey; }
    public String passwordHash() { return passwordHash; }
    public Role role() { return role; }
    public String transporterId() { return transporterId; }
    public String customerName() { return customerName; }
    public boolean enabled() { return enabled; }
    public boolean emailEnabled() { return emailEnabled; }
    public void setEmailEnabled(boolean emailEnabled) { this.emailEnabled = emailEnabled; }
    public Instant createdAt() { return createdAt; }
    public void disable() { enabled = false; }
}
