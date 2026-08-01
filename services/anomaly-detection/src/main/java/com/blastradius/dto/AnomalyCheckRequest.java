package com.blastradius.dto;

public class AnomalyCheckRequest {
    private String serviceName;
    private int responseTimeMs;
    private int statusCode;
    private double cpuUsage;
    private double memoryUsage;
    private long timestamp;

    public AnomalyCheckRequest() {}

    public String getServiceName() { return serviceName; }
    public int getResponseTimeMs() { return responseTimeMs; }
    public int getStatusCode() { return statusCode; }
    public double getCpuUsage() { return cpuUsage; }
    public double getMemoryUsage() { return memoryUsage; }
    public long getTimestamp() { return timestamp; }

    public void setServiceName(String serviceName) { this.serviceName = serviceName; }
    public void setResponseTimeMs(int responseTimeMs) { this.responseTimeMs = responseTimeMs; }
    public void setStatusCode(int statusCode) { this.statusCode = statusCode; }
    public void setCpuUsage(double cpuUsage) { this.cpuUsage = cpuUsage; }
    public void setMemoryUsage(double memoryUsage) { this.memoryUsage = memoryUsage; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }
}
