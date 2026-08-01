package com.blastradius.dto;

public class IncidentRequest {
    private String title;
    private String description;
    private int severity = 3;
    private String affectedService;
    private String correlationKey;
    private boolean computeBlastRadius = true;
    private Long orgId;

    public IncidentRequest() {}

    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public int getSeverity() { return severity; }
    public String getAffectedService() { return affectedService; }
    public String getCorrelationKey() { return correlationKey; }
    public boolean isComputeBlastRadius() { return computeBlastRadius; }
    public Long getOrgId() { return orgId; }

    public void setTitle(String title) { this.title = title; }
    public void setDescription(String description) { this.description = description; }
    public void setSeverity(int severity) { this.severity = severity; }
    public void setAffectedService(String affectedService) { this.affectedService = affectedService; }
    public void setCorrelationKey(String correlationKey) { this.correlationKey = correlationKey; }
    public void setComputeBlastRadius(boolean computeBlastRadius) { this.computeBlastRadius = computeBlastRadius; }
    public void setOrgId(Long orgId) { this.orgId = orgId; }
}