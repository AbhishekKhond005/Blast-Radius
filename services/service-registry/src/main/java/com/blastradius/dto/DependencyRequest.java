package com.blastradius.dto;

public class DependencyRequest {
    private Long sourceServiceId;
    private Long targetServiceId;
    private String type = "SYNC";

    public DependencyRequest() {}

    public Long getSourceServiceId() { return sourceServiceId; }
    public Long getTargetServiceId() { return targetServiceId; }
    public String getType() { return type; }
}