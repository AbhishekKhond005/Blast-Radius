package com.blastradius.dto;

public class ServiceRequest {
    private String name;
    private String description;
    private String owner;
    private Long orgId;

    public ServiceRequest() {}

    public String getName() { return name; }
    public String getDescription() { return description; }
    public String getOwner() { return owner; }
    public Long getOrgId() { return orgId; }
}