package com.blastradius.service;

import com.blastradius.dto.AnomalyCheckRequest;
import com.blastradius.dto.AnomalyCheckResponse;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class AnomalyDetector {

    // Simple static thresholds for Phase 1 MVP
    private static final int RESPONSE_TIME_THRESHOLD_MS = 2000;
    private static final int ERROR_STATUS_THRESHOLD = 500;
    private static final double CPU_THRESHOLD = 0.90;
    private static final double MEMORY_THRESHOLD = 0.95;

    public AnomalyCheckResponse check(AnomalyCheckRequest request) {
        List<String> reasons = new ArrayList<>();
        int severity = 0;

        if (request.getResponseTimeMs() > RESPONSE_TIME_THRESHOLD_MS) {
            reasons.add("Response time " + request.getResponseTimeMs() + "ms exceeds threshold");
            severity++;
        }

        if (request.getStatusCode() >= ERROR_STATUS_THRESHOLD) {
            reasons.add("HTTP " + request.getStatusCode() + " error");
            severity += 2;
        }

        if (request.getCpuUsage() > CPU_THRESHOLD) {
            reasons.add("CPU usage " + (request.getCpuUsage() * 100) + "% exceeds threshold");
            severity++;
        }

        if (request.getMemoryUsage() > MEMORY_THRESHOLD) {
            reasons.add("Memory usage " + (request.getMemoryUsage() * 100) + "% exceeds threshold");
            severity++;
        }

        boolean anomalous = !reasons.isEmpty();
        return new AnomalyCheckResponse(anomalous, request.getServiceName(),
                Math.min(severity, 5), reasons);
    }
}