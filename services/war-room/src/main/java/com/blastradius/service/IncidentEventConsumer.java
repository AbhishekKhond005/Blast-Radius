package com.blastradius.service;

import com.blastradius.model.TimelineEvent;
import com.blastradius.repository.TimelineEventRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class IncidentEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(IncidentEventConsumer.class);
    private final ObjectMapper objectMapper;
    private final TimelineEventRepository timelineEventRepository;
    private final SimpMessagingTemplate messagingTemplate;

    public IncidentEventConsumer(ObjectMapper objectMapper,
                                  TimelineEventRepository timelineEventRepository,
                                  SimpMessagingTemplate messagingTemplate) {
        this.objectMapper = objectMapper;
        this.timelineEventRepository = timelineEventRepository;
        this.messagingTemplate = messagingTemplate;
    }

    @KafkaListener(topics = {"incident.created", "incident.updated", "incident.resolved"}, groupId = "war-room-group")
    public void consume(String message) {
        try {
            Map<String, Object> payload = objectMapper.readValue(message, new TypeReference<Map<String, Object>>() {});
            String topic = extractTopic(message); // We'll extract from headers ideally, but payload works

            Number incidentIdNum = (Number) payload.get("incidentId");
            Long incidentId = incidentIdNum != null ? incidentIdNum.longValue() : 0L;
            String eventType = (String) payload.getOrDefault("status", "EVENT");
            String serviceName = (String) payload.getOrDefault("affectedService", "unknown");

            // Store as timeline event
            TimelineEvent event = new TimelineEvent(
                    incidentId,
                    eventType,
                    "Event: " + eventType + " for " + serviceName,
                    "system"
            );
            event = timelineEventRepository.save(event);

            // Broadcast via WebSocket
            Map<String, Object> wsMessage = Map.of(
                    "incidentId", incidentId,
                    "eventType", eventType,
                    "serviceName", serviceName,
                    "payload", payload,
                    "timelineEventId", event.getId(),
                    "timestamp", System.currentTimeMillis()
            );
            String wsJson = objectMapper.writeValueAsString(wsMessage);
            messagingTemplate.convertAndSend("/topic/incidents", wsJson);

            log.info("Broadcast incident event for {} via WebSocket: type={}", incidentId, eventType);

        } catch (Exception e) {
            log.warn("Failed to process incident event: {}", e.getMessage());
        }
    }

    private String extractTopic(String message) {
        // Simple heuristic - look for status field
        if (message.contains("\"RESOLVED\"")) return "incident.resolved";
        if (message.contains("\"ACKNOWLEDGED\"")) return "incident.updated";
        return "incident.created";
    }
}