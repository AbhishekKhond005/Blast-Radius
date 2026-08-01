package com.blastradius.dto;

import java.util.List;

public class BlastRadiusResult {
    private Long sourceServiceId;
    private String sourceServiceName;
    private int totalAffected;
    private List<AffectedService> affectedServices;

    public BlastRadiusResult() {}

    public BlastRadiusResult(Long sourceServiceId, String sourceServiceName,
                             int totalAffected, List<AffectedService> affectedServices) {
        this.sourceServiceId = sourceServiceId;
        this.sourceServiceName = sourceServiceName;
        this.totalAffected = totalAffected;
        this.affectedServices = affectedServices;
    }

    public Long getSourceServiceId() { return sourceServiceId; }
    public String getSourceServiceName() { return sourceServiceName; }
    public int getTotalAffected() { return totalAffected; }
    public List<AffectedService> getAffectedServices() { return affectedServices; }

    public void setSourceServiceId(Long sourceServiceId) { this.sourceServiceId = sourceServiceId; }
    public void setSourceServiceName(String sourceServiceName) { this.sourceServiceName = sourceServiceName; }
    public void setTotalAffected(int totalAffected) { this.totalAffected = totalAffected; }
    public void setAffectedServices(List<AffectedService> affectedServices) { this.affectedServices = affectedServices; }

    public static class AffectedService {
        private Long id;
        private String name;
        private String description;
        private String owner;
        private String status;
        private int depth;

        public AffectedService() {}

        public AffectedService(Long id, String name, String description, String owner,
                               String status, int depth) {
            this.id = id;
            this.name = name;
            this.description = description;
            this.owner = owner;
            this.status = status;
            this.depth = depth;
        }

        public Long getId() { return id; }
        public String getName() { return name; }
        public String getDescription() { return description; }
        public String getOwner() { return owner; }
        public String getStatus() { return status; }
        public int getDepth() { return depth; }
    }
}