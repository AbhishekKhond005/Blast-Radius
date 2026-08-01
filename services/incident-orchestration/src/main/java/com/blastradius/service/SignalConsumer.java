package com.blastradius.service;

import com.blastradius.client.ServiceRegistryClient;
import com.blastradius.dto.BlastRadiusResult;
import com.blastradius.dto.IncidentRequest;
import com.blastradius.entity.OutboxEvent;
import com.blastradius.model.Incident;
import com.blastradius.repository.IncidentRepository;
import com.blastradius.repository.OutboxEventRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;

@Service
public class SignalConsumer {

    private static final Logger log = LoggerFactory.getLogger(SignalConsumer.class);
    private final ObjectMapper objectMapper;
    private final IncidentRepository incidentRepository;
    private final OutboxEventRepository outboxRepository;
    private final ServiceRegistryClient serviceRegistryClient;

    public SignalConsumer(ObjectMapper objectMapper,
                          IncidentRepository incidentRepository,
                          OutboxEventRepository outboxRepository,
                          ServiceRegistryClient serviceRegistryClient) {
        this.objectMapper = objectMapper;
        this.incidentRepository = incidentRepository;
        this.outboxRepository = outboxRepository;
        this.serviceRegistryClient = serviceRegistryClient;
    }

    @KafkaListener(topics = "signal.detected", groupId = "incident-orchestration-group")
    @Transactional
    public void consume(String message) {
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> payload = objectMapper.readValue(message, Map.class);
            String serviceName = (String) payload.get("serviceName");
            int severity = ((Number) payload.getOrDefault("severity", 3)).intValue();
            @SuppressWarnings("unchecked")
            java.util.List<String> reasons = (java.util.List<String>) payload.get("reasons");
            @SuppressWarnings("unchecked")
            Map<String, Object> metrics = (Map<String, Object>) payload.get("metrics");

            String correlationKey = "signal-" + serviceName + "-" + Instant.now().toEpochMilli();

            // Check for existing OPEN incident for this service
            java.util.Optional<Incident> openIncident = incidentRepository.findByAffectedServiceAndStatus(serviceName, "OPEN");
            if (openIncident.isPresent()) {
                log.info("Open incident already exists for {} (id={}), updating rather than creating new",
                        serviceName, openIncident.get().getId());
                return;
            }

            // Build incident request
            IncidentRequest request = new IncidentRequest();
            request.setTitle("Anomaly detected: " + serviceName);
            request.setDescription("Anomaly detected on " + serviceName + ": " + String.join("; ", reasons));
            request.setSeverity(severity);
            request.setAffectedService(serviceName);
            request.setCorrelationKey(correlationKey);
            request.setComputeBlastRadius(true);

            // Compute blast radius
            String blastRadiusJson = null;
            String affectedServiceName = null;
            try {
                BlastRadiusResult blastRadius = serviceRegistryClient.getBlastRadiusByName(serviceName, 3);
                blastRadiusJson = objectMapper.writeValueAsString(blastRadius);
                affectedServiceName = blastRadius.getSourceServiceName();
                log.info("Blast radius computed: {} affected services for {}", blastRadius.getTotalAffected(), serviceName);
            } catch (Exception e) {
                log.warn("Could not compute blast radius for {}: {}", serviceName, e.getMessage());
                blastRadiusJson = "{\"note\": \"Blast radius unavailable for " + serviceName + "\"}";
                affectedServiceName = serviceName;
            }

            // Create incident (same DB transaction)
            Incident incident = new Incident(request.getTitle(), request.getDescription(), request.getSeverity(), serviceName);
            incident.setCorrelationKey(correlationKey);
            incident.setBlastRadiusJson(blastRadiusJson);
            incident.setAffectedServiceName(affectedServiceName);
            incident = incidentRepository.save(incident);

            // Write to outbox instead of publishing directly to Kafka.
            // The OutboxPoller will pick this up and publish to Kafka asynchronously.
            String eventPayload = objectMapper.writeValueAsString(Map.of(
                    "incidentId", incident.getId(),
                    "title", incident.getTitle(),
                    "severity", incident.getSeverity(),
                    "status", incident.getStatus(),
                    "affectedService", serviceName,
                    "affectedServiceName", affectedServiceName != null ? affectedServiceName : serviceName,
                    "blastRadiusJson", blastRadiusJson,
                    "correlationKey", correlationKey,
                    "reasons", reasons,
                    "timestamp", Instant.now().toEpochMilli()
            ));
            outboxRepository.save(new OutboxEvent("incident.created", serviceName, eventPayload));

            log.info("Incident {} created for {}, event written to outbox", incident.getId(), serviceName);

        } catch (Exception e) {
            log.error("Failed to process signal.detected message", e);
        }
    }
}
