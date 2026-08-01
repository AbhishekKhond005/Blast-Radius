package com.blastradius.service;

import com.blastradius.dto.NotificationRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Service
public class IncidentConsumer {

    private static final Logger log = LoggerFactory.getLogger(IncidentConsumer.class);
    private static final String ESCALATION_KEY_PREFIX = "escalation:incident:";
    private static final long ESCALATION_DELAY_MINUTES = 5;

    private final ObjectMapper objectMapper;
    private final NotificationService notificationService;
    private final StringRedisTemplate redisTemplate;
    private final KafkaTemplate<String, String> kafkaTemplate;

    public IncidentConsumer(ObjectMapper objectMapper,
                            NotificationService notificationService,
                            StringRedisTemplate redisTemplate,
                            KafkaTemplate<String, String> kafkaTemplate) {
        this.objectMapper = objectMapper;
        this.notificationService = notificationService;
        this.redisTemplate = redisTemplate;
        this.kafkaTemplate = kafkaTemplate;
    }

    @KafkaListener(topics = "incident.created", groupId = "escalation-group")
    public void consume(String message) {
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> payload = objectMapper.readValue(message, Map.class);
            Number incidentIdNum = (Number) payload.get("incidentId");
            String incidentId = incidentIdNum != null ? incidentIdNum.toString() : "unknown";
            String serviceName = (String) payload.getOrDefault("affectedService", "unknown");
            String title = (String) payload.getOrDefault("title", "Incident");
            int severity = ((Number) payload.getOrDefault("severity", 3)).intValue();
            @SuppressWarnings("unchecked")
            java.util.List<String> reasons = (java.util.List<String>) payload.getOrDefault("reasons", java.util.List.of());

            log.info("Incident created event received: id={}, service={}, severity={}", incidentId, serviceName, severity);

            // Immediate notification for high severity
            if (severity <= 2) {
                NotificationRequest notification = new NotificationRequest();
                notification.setType("EMAIL");
                notification.setRecipient("oncall@blastradius.local");
                notification.setSubject("[" + (severity == 1 ? "CRITICAL" : "MAJOR") + "] " + title);
                notification.setMessage("Incident #" + incidentId + " on " + serviceName + "\n\nSeverity: " + severity + "\nReasons: " + String.join(", ", reasons) + "\n\nAction required immediately.");
                notification.setSeverity(severity);
                notification.setIncidentId(incidentId);
                notificationService.send(notification);
            }

            // Start escalation timer in Redis (set a key with TTL for automated escalation)
            String escalationKey = ESCALATION_KEY_PREFIX + incidentId;
            redisTemplate.opsForValue().set(escalationKey, "pending", ESCALATION_DELAY_MINUTES, TimeUnit.MINUTES);

            // Check if auto-escalation is needed after timer (simulated by checking Redis key expiration)
            // In production this would be a scheduled task; for MVP we log it
            log.info("Escalation timer set for incident {}: {}min", incidentId, ESCALATION_DELAY_MINUTES);

            // Publish notification event
            Map<String, Object> notifEvent = Map.of(
                    "incidentId", incidentId,
                    "type", "INCIDENT_CREATED",
                    "severity", severity,
                    "serviceName", serviceName,
                    "message", "Notification sent for incident #" + incidentId,
                    "timestamp", System.currentTimeMillis()
            );
            kafkaTemplate.send("notification.send", incidentId, objectMapper.writeValueAsString(notifEvent));

        } catch (Exception e) {
            log.error("Failed to process incident.created message", e);
        }
    }

    @KafkaListener(topics = "incident.resolved", groupId = "escalation-group")
    public void consumeResolved(String message) {
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> payload = objectMapper.readValue(message, Map.class);
            String incidentId = payload.getOrDefault("incidentId", "unknown").toString();

            // Clear escalation timer
            String escalationKey = ESCALATION_KEY_PREFIX + incidentId;
            redisTemplate.delete(escalationKey);
            log.info("Escalation timer cleared for resolved incident {}", incidentId);

        } catch (Exception e) {
            log.warn("Failed to process incident.resolved message", e);
        }
    }
}
