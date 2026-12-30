package com.demo.trucking.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Locale;

@Entity
@Table(name = "transporters")
public class Transporter {
    @Id
    private String id;
    @Column(nullable = false, unique = true)
    private String name;
    @Column(name = "name_key", nullable = false, unique = true)
    private String nameKey;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Transporter() {
    }

    public Transporter(String id, String name, Instant createdAt) {
        this.id = id;
        this.name = name;
        this.nameKey = name.toLowerCase(Locale.ROOT);
        this.createdAt = createdAt;
    }

    public String id() { return id; }
    public String name() { return name; }
    public Instant createdAt() { return createdAt; }
}
