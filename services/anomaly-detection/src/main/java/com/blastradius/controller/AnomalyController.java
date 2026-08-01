package com.blastradius.controller;

import com.blastradius.dto.AnomalyCheckRequest;
import com.blastradius.dto.AnomalyCheckResponse;
import com.blastradius.service.AnomalyDetector;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/anomalies")
public class AnomalyController {

    private final AnomalyDetector anomalyDetector;

    public AnomalyController(AnomalyDetector anomalyDetector) {
        this.anomalyDetector = anomalyDetector;
    }

    @PostMapping("/check")
    public ResponseEntity<AnomalyCheckResponse> checkAnomaly(@RequestBody AnomalyCheckRequest request) {
        AnomalyCheckResponse response = anomalyDetector.check(request);
        return ResponseEntity.ok(response);
    }
}