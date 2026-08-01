package com.blastradius.service;

import com.blastradius.client.ServiceRegistryClient;
import com.blastradius.dto.BlastRadiusResult;
import com.blastradius.dto.IncidentRequest;
import com.blastradius.model.Incident;
import com.blastradius.repository.IncidentRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Optional;

@Service
public class IncidentService {

    private static final Logger log = LoggerFactory.getLogger(IncidentService.class);
    private final IncidentRepository incidentRepository;
    private final ServiceRegistryClient serviceRegistryClient;
    private final ObjectMapper objectMapper;

    public IncidentService(IncidentRepository incidentRepository,
                           ServiceRegistryClient serviceRegistryClient,
                           ObjectMapper objectMapper) {
        this.incidentRepository = incidentRepository;
        this.serviceRegistryClient = serviceRegistryClient;
        this.objectMapper = objectMapper;
    }

    public Incident createIncident(IncidentRequest request) {
        // Deduplicate by correlation key
        if (request.getCorrelationKey() != null) {
            Optional<Incident> existing = incidentRepository.findByCorrelationKey(request.getCorrelationKey());
            if (existing.isPresent()) {
                log.info("Duplicate incident prevented for correlationKey: {}", request.getCorrelationKey());
                return existing.get();
            }
        }

        Incident incident = new Incident(
                request.getTitle(),
                request.getDescription(),
                request.getSeverity(),
                request.getAffectedService()
        );

        if (request.getCorrelationKey() != null) {
            incident.setCorrelationKey(request.getCorrelationKey());
        }
        if (request.getOrgId() != null) {
            incident.setOrgId(request.getOrgId());
        }

        // Compute blast radius if requested
        if (request.isComputeBlastRadius() && request.getAffectedService() != null) {
            try {
                Long serviceId = Long.parseLong(request.getAffectedService());
                BlastRadiusResult blastRadius = serviceRegistryClient.getBlastRadius(serviceId, 3);
                incident.setBlastRadiusJson(objectMapper.writeValueAsString(blastRadius));
                incident.setAffectedServiceName(blastRadius.getSourceServiceName());
                log.info("Blast radius computed: {} affected services for service ID {}",
                        blastRadius.getTotalAffected(), serviceId);
            } catch (NumberFormatException e) {
                log.warn("Invalid service ID for blast radius: {}", request.getAffectedService());
            } catch (Exception e) {
                log.warn("Failed to compute blast radius (circuit breaker?): {}", e.getMessage());
                incident.setBlastRadiusJson("{\"error\": \"Blast radius unavailable\"}");
            }
        }

        return incidentRepository.save(incident);
    }

    public Optional<Incident> acknowledgeIncident(Long id) {
        return incidentRepository.findById(id)
                .map(incident -> {
                    incident.setStatus("ACKNOWLEDGED");
                    incident.setAcknowledgedAt(Instant.now());
                    return incidentRepository.save(incident);
                });
    }

    public Optional<Incident> resolveIncident(Long id) {
        return incidentRepository.findById(id)
                .map(incident -> {
                    incident.setStatus("RESOLVED");
                    incident.setResolvedAt(Instant.now());
                    return incidentRepository.save(incident);
                });
    }
}