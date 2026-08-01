package com.blastradius.dto;

import com.blastradius.model.Incident;
import java.time.Instant;

public class IncidentResponse {
    private Long id;
    private String title;
    private String description;
    private int severity;
    private String status;
    private String affectedService;
    private String affectedServiceName;
    private String blastRadiusJson;
    private Long orgId;
    private Instant createdAt;
    private Instant acknowledgedAt;
    private Instant resolvedAt;
    private Instant updatedAt;

    public IncidentResponse() {}

    public static IncidentResponse fromEntity(Incident incident) {
        IncidentResponse resp = new IncidentResponse();
        resp.id = incident.getId();
        resp.title = incident.getTitle();
        resp.description = incident.getDescription();
        resp.severity = incident.getSeverity();
        resp.status = incident.getStatus();
        resp.affectedService = incident.getAffectedService();
        resp.affectedServiceName = incident.getAffectedServiceName();
        resp.blastRadiusJson = incident.getBlastRadiusJson();
        resp.orgId = incident.getOrgId();
        resp.createdAt = incident.getCreatedAt();
        resp.acknowledgedAt = incident.getAcknowledgedAt();
        resp.resolvedAt = incident.getResolvedAt();
        resp.updatedAt = incident.getUpdatedAt();
        return resp;
    }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public int getSeverity() { return severity; }
    public String getStatus() { return status; }
    public String getAffectedService() { return affectedService; }
    public String getAffectedServiceName() { return affectedServiceName; }
    public String getBlastRadiusJson() { return blastRadiusJson; }
    public Long getOrgId() { return orgId; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getAcknowledgedAt() { return acknowledgedAt; }
    public Instant getResolvedAt() { return resolvedAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}