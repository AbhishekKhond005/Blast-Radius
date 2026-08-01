package com.blastradius.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "incidents")
public class Incident {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(length = 2000)
    private String description;

    @Column(nullable = false)
    private int severity = 3; // 1=CRITICAL, 2=MAJOR, 3=MINOR, 4=WARNING, 5=INFO

    @Column(nullable = false)
    private String status = "OPEN"; // OPEN, ACKNOWLEDGED, RESOLVED, CLOSED

    private String affectedService;
    private String affectedServiceName;

    @Column(length = 4000)
    private String blastRadiusJson; // JSON snapshot of blast radius

    @Column(unique = true)
    private String correlationKey; // For deduplication

    /** Org ID for multi-tenant isolation */
    private Long orgId;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    private Instant acknowledgedAt;
    private Instant resolvedAt;
    private Instant updatedAt;

    public Incident() {}

    public Incident(String title, String description, int severity, String affectedService) {
        this.title = title;
        this.description = description;
        this.severity = severity;
        this.affectedService = affectedService;
    }

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public int getSeverity() { return severity; }
    public String getStatus() { return status; }
    public String getAffectedService() { return affectedService; }
    public String getAffectedServiceName() { return affectedServiceName; }
    public String getBlastRadiusJson() { return blastRadiusJson; }
    public String getCorrelationKey() { return correlationKey; }
    public Long getOrgId() { return orgId; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getAcknowledgedAt() { return acknowledgedAt; }
    public Instant getResolvedAt() { return resolvedAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void setTitle(String title) { this.title = title; }
    public void setDescription(String description) { this.description = description; }
    public void setSeverity(int severity) { this.severity = severity; }
    public void setStatus(String status) { this.status = status; }
    public void setAffectedService(String affectedService) { this.affectedService = affectedService; }
    public void setAffectedServiceName(String affectedServiceName) { this.affectedServiceName = affectedServiceName; }
    public void setBlastRadiusJson(String blastRadiusJson) { this.blastRadiusJson = blastRadiusJson; }
    public void setCorrelationKey(String correlationKey) { this.correlationKey = correlationKey; }
    public void setOrgId(Long orgId) { this.orgId = orgId; }
    public void setAcknowledgedAt(Instant acknowledgedAt) { this.acknowledgedAt = acknowledgedAt; }
    public void setResolvedAt(Instant resolvedAt) { this.resolvedAt = resolvedAt; }
}