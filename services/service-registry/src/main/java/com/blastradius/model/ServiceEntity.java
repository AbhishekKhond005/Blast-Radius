package com.blastradius.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "services")
public class ServiceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String name;

    private String description;

    private String owner;

    @Column(nullable = false)
    private String status = "UNKNOWN";

    /** Org ID for multi-tenant isolation */
    private Long orgId;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public ServiceEntity() {}

    public ServiceEntity(String name, String description, String owner) {
        this.name = name;
        this.description = description;
        this.owner = owner;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public String getOwner() { return owner; }
    public String getStatus() { return status; }
    public Long getOrgId() { return orgId; }
    public Instant getCreatedAt() { return createdAt; }

    public void setName(String name) { this.name = name; }
    public void setDescription(String description) { this.description = description; }
    public void setOwner(String owner) { this.owner = owner; }
    public void setStatus(String status) { this.status = status; }
    public void setOrgId(Long orgId) { this.orgId = orgId; }
}