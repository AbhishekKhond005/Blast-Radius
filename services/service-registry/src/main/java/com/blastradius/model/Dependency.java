package com.blastradius.model;

import jakarta.persistence.*;

@Entity
@Table(name = "dependencies",
       uniqueConstraints = @UniqueConstraint(columnNames = {"source_service_id", "target_service_id"}))
public class Dependency {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_service_id", nullable = false)
    private ServiceEntity sourceService;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "target_service_id", nullable = false)
    private ServiceEntity targetService;

    @Column(nullable = false)
    private String type = "SYNC"; // SYNC, ASYNC, GRPC, MESSAGING

    public Dependency() {}

    public Dependency(ServiceEntity sourceService, ServiceEntity targetService, String type) {
        this.sourceService = sourceService;
        this.targetService = targetService;
        this.type = type;
    }

    public Long getId() { return id; }
    public ServiceEntity getSourceService() { return sourceService; }
    public ServiceEntity getTargetService() { return targetService; }
    public String getType() { return type; }

    public void setSourceService(ServiceEntity sourceService) { this.sourceService = sourceService; }
    public void setTargetService(ServiceEntity targetService) { this.targetService = targetService; }
    public void setType(String type) { this.type = type; }
}