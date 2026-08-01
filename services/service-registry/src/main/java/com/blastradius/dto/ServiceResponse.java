package com.blastradius.dto;

import com.blastradius.model.ServiceEntity;
import java.time.Instant;

public class ServiceResponse {
    private Long id;
    private String name;
    private String description;
    private String owner;
    private String status;
    private Long orgId;
    private Instant createdAt;

    public ServiceResponse() {}

    public static ServiceResponse fromEntity(ServiceEntity entity) {
        ServiceResponse resp = new ServiceResponse();
        resp.id = entity.getId();
        resp.name = entity.getName();
        resp.description = entity.getDescription();
        resp.owner = entity.getOwner();
        resp.status = entity.getStatus();
        resp.orgId = entity.getOrgId();
        resp.createdAt = entity.getCreatedAt();
        return resp;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public String getOwner() { return owner; }
    public String getStatus() { return status; }
    public Long getOrgId() { return orgId; }
    public Instant getCreatedAt() { return createdAt; }
}