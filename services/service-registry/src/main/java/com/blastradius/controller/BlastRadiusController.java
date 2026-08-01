package com.blastradius.controller;

import com.blastradius.dto.BlastRadiusResult;
import com.blastradius.dto.BlastRadiusResult.AffectedService;
import com.blastradius.dto.ConfidenceBlastRadiusResult;
import com.blastradius.dto.ConfidenceBlastRadiusResult.AffectedServiceWithScore;
import com.blastradius.repository.DependencyRepository;
import com.blastradius.repository.ServiceRepository;
import com.blastradius.service.BlastRadiusCalculator;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/blast-radius")
public class BlastRadiusController {

    private final DependencyRepository dependencyRepository;
    private final ServiceRepository serviceRepository;
    private final BlastRadiusCalculator calculator;

    public BlastRadiusController(DependencyRepository dependencyRepository,
                                  ServiceRepository serviceRepository,
                                  BlastRadiusCalculator calculator) {
        this.dependencyRepository = dependencyRepository;
        this.serviceRepository = serviceRepository;
        this.calculator = calculator;
    }

    // ---- PostgreSQL recursive CTE endpoint (Phase 1/2) ----

    @GetMapping("/by-name/{serviceName}")
    public ResponseEntity<BlastRadiusResult> getBlastRadiusByName(
            @PathVariable String serviceName,
            @RequestParam(defaultValue = "3") int maxDepth) {
        java.util.Optional<com.blastradius.model.ServiceEntity> serviceOpt = serviceRepository.findByName(serviceName);
        if (serviceOpt.isEmpty()) {
            BlastRadiusResult fallback = new BlastRadiusResult();
            fallback.setSourceServiceName(serviceName);
            fallback.setTotalAffected(1);
            fallback.setAffectedServices(java.util.List.of());
            return ResponseEntity.ok(fallback);
        }
        return getBlastRadius(serviceOpt.get().getId(), maxDepth);
    }

    @GetMapping("/{serviceId}")
    public ResponseEntity<BlastRadiusResult> getBlastRadius(
            @PathVariable Long serviceId,
            @RequestParam(defaultValue = "3") int depth) {

        var serviceOpt = serviceRepository.findById(serviceId);
        if (serviceOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        List<Object[]> results = dependencyRepository.findBlastRadius(serviceId, depth);

        List<AffectedService> affected = results.stream()
                .map(row -> new AffectedService(
                        ((Number) row[0]).longValue(),
                        (String) row[1],
                        (String) row[2],
                        (String) row[3],
                        (String) row[4],
                        ((Number) row[6]).intValue()
                ))
                .toList();

        BlastRadiusResult blastRadius = new BlastRadiusResult(
                serviceId,
                serviceOpt.get().getName(),
                affected.size(),
                affected
        );

        return ResponseEntity.ok(blastRadius);
    }

    // ---- Neo4j confidence-weighted endpoint (Phase 3) ----

    @GetMapping("/confidence/{serviceName}")
    public ResponseEntity<ConfidenceBlastRadiusResult> getConfidenceBlastRadius(
            @PathVariable String serviceName,
            @RequestParam(defaultValue = "3") int maxDepth,
            @RequestParam(defaultValue = "0.5") double decayFactor) {

        if (!calculator.isNeo4jAvailable()) {
            return ResponseEntity.ok(new ConfidenceBlastRadiusResult(
                    serviceName, 0, "neo4j-unavailable", List.of()));
        }

        List<BlastRadiusCalculator.AffectedServiceWithConfidence> results =
                calculator.computeBlastRadius(serviceName, maxDepth, decayFactor);

        List<AffectedServiceWithScore> affected = results.stream()
                .map(r -> new AffectedServiceWithScore(
                        r.name, r.description, r.owner, r.status, r.depth, r.confidence))
                .toList();

        ConfidenceBlastRadiusResult response = new ConfidenceBlastRadiusResult(
                serviceName, affected.size(), "confidence-decay-neo4j", affected);

        return ResponseEntity.ok(response);
    }

    @PostMapping("/co-occurrence")
    public ResponseEntity<String> recordCoOccurrence(@RequestBody CoOccurrenceRequest request) {
        calculator.recordCoOccurrence(request.serviceA, request.serviceB);
        return ResponseEntity.ok("Co-occurrence recorded");
    }

    public static class CoOccurrenceRequest {
        public String serviceA;
        public String serviceB;
    }
}