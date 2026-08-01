package com.blastradius.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "sla_objectives")
public class SlaObjective {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String serviceName;

    /** Target availability as a decimal (e.g., 0.999 for 99.9%) */
    @Column(nullable = false)
    private double targetAvailability;

    /** SLO window in days for error budget calculation */
    @Column(nullable = false)
    private int windowDays = 30;

    /** Owner/team responsible for this SLO */
    private String owner;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    private Instant updatedAt;

    public SlaObjective() {}

    public SlaObjective(String serviceName, double targetAvailability, int windowDays, String owner) {
        this.serviceName = serviceName;
        this.targetAvailability = targetAvailability;
        this.windowDays = windowDays;
        this.owner = owner;
    }

    @PrePersist
    protected void onCreate() {
        createdAt = Instant.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getServiceName() { return serviceName; }
    public void setServiceName(String serviceName) { this.serviceName = serviceName; }

    public double getTargetAvailability() { return targetAvailability; }
    public void setTargetAvailability(double targetAvailability) { this.targetAvailability = targetAvailability; }

    public int getWindowDays() { return windowDays; }
    public void setWindowDays(int windowDays) { this.windowDays = windowDays; }

    public String getOwner() { return owner; }
    public void setOwner(String owner) { this.owner = owner; }

    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
