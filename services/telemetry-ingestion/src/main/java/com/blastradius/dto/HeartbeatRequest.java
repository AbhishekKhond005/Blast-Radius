package com.blastradius.dto;

public class HeartbeatRequest {
    private String serviceName;
    private String endpoint;
    private int responseTimeMs;
    private int statusCode;
    private double cpuUsage;
    private double memoryUsage;
    private long timestamp;

    public HeartbeatRequest() {}

    public String getServiceName() { return serviceName; }
    public String getEndpoint() { return endpoint; }
    public int getResponseTimeMs() { return responseTimeMs; }
    public int getStatusCode() { return statusCode; }
    public double getCpuUsage() { return cpuUsage; }
    public double getMemoryUsage() { return memoryUsage; }
    public long getTimestamp() { return timestamp; }
}