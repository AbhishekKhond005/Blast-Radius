package com.blastradius.dto;

import java.util.List;

public class AnomalyCheckResponse {
    private boolean anomalous;
    private String serviceName;
    private int severity; // 1-5
    private List<String> reasons;

    public AnomalyCheckResponse() {}

    public AnomalyCheckResponse(boolean anomalous, String serviceName, int severity, List<String> reasons) {
        this.anomalous = anomalous;
        this.serviceName = serviceName;
        this.severity = severity;
        this.reasons = reasons;
    }

    public boolean isAnomalous() { return anomalous; }
    public String getServiceName() { return serviceName; }
    public int getSeverity() { return severity; }
    public List<String> getReasons() { return reasons; }
}