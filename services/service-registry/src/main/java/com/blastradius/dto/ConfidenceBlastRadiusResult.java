package com.blastradius.dto;

import java.util.List;

public class ConfidenceBlastRadiusResult {
    private String sourceServiceName;
    private int totalAffected;
    private String algorithm;
    private List<AffectedServiceWithScore> affectedServices;

    public ConfidenceBlastRadiusResult() {}

    public ConfidenceBlastRadiusResult(String sourceServiceName, int totalAffected,
                                        String algorithm,
                                        List<AffectedServiceWithScore> affectedServices) {
        this.sourceServiceName = sourceServiceName;
        this.totalAffected = totalAffected;
        this.algorithm = algorithm;
        this.affectedServices = affectedServices;
    }

    public String getSourceServiceName() { return sourceServiceName; }
    public int getTotalAffected() { return totalAffected; }
    public String getAlgorithm() { return algorithm; }
    public List<AffectedServiceWithScore> getAffectedServices() { return affectedServices; }

    public void setSourceServiceName(String sourceServiceName) { this.sourceServiceName = sourceServiceName; }
    public void setTotalAffected(int totalAffected) { this.totalAffected = totalAffected; }
    public void setAlgorithm(String algorithm) { this.algorithm = algorithm; }
    public void setAffectedServices(List<AffectedServiceWithScore> affectedServices) {
        this.affectedServices = affectedServices;
    }

    public static class AffectedServiceWithScore {
        private String name;
        private String description;
        private String owner;
        private String status;
        private int depth;
        private double confidence;

        public AffectedServiceWithScore() {}

        public AffectedServiceWithScore(String name, String description, String owner,
                                         String status, int depth, double confidence) {
            this.name = name;
            this.description = description;
            this.owner = owner;
            this.status = status;
            this.depth = depth;
            this.confidence = confidence;
        }

        public String getName() { return name; }
        public String getDescription() { return description; }
        public String getOwner() { return owner; }
        public String getStatus() { return status; }
        public int getDepth() { return depth; }
        public double getConfidence() { return confidence; }

        public void setName(String name) { this.name = name; }
        public void setDescription(String description) { this.description = description; }
        public void setOwner(String owner) { this.owner = owner; }
        public void setStatus(String status) { this.status = status; }
        public void setDepth(int depth) { this.depth = depth; }
        public void setConfidence(double confidence) { this.confidence = confidence; }
    }
}
