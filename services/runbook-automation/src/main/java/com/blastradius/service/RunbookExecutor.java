package com.blastradius.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class RunbookExecutor {

    private static final Logger log = LoggerFactory.getLogger(RunbookExecutor.class);
    private final ObjectMapper objectMapper;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final Map<String, List<RunbookStep>> runbooks = new ConcurrentHashMap<>();

    public record RunbookStep(String action, String target, String params) {}

    public RunbookExecutor(ObjectMapper objectMapper, KafkaTemplate<String, String> kafkaTemplate) {
        this.objectMapper = objectMapper;
        this.kafkaTemplate = kafkaTemplate;
        loadDefaultRunbooks();
    }

    private void loadDefaultRunbooks() {
        runbooks.put("high-cpu", List.of(
                new RunbookStep("SCALE_UP", "service", "cpu-threshold=0.9"),
                new RunbookStep("RESTART", "service", "graceful=true"),
                new RunbookStep("NOTIFY", "team", "CPU remediation applied")
        ));
        runbooks.put("high-memory", List.of(
                new RunbookStep("RESTART", "service", "graceful=true"),
                new RunbookStep("INCREASE_MEM", "infra", "memory-mb=2048"),
                new RunbookStep("NOTIFY", "team", "Memory remediation applied")
        ));
        runbooks.put("error-rate", List.of(
                new RunbookStep("CLEAR_CACHE", "service", "full=true"),
                new RunbookStep("RESTART", "service", "rolling=true"),
                new RunbookStep("NOTIFY", "team", "Error rate remediation applied")
        ));
        runbooks.put("default", List.of(
                new RunbookStep("LOG", "system", "No matching runbook; manual intervention required"),
                new RunbookStep("NOTIFY", "oncall", "Manual intervention needed")
        ));
    }

    @KafkaListener(topics = "incident.created", groupId = "runbook-group")
    public void consume(String message) {
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> payload = objectMapper.readValue(message, Map.class);
            String incidentId = payload.getOrDefault("incidentId", "unknown").toString();
            String serviceName = (String) payload.getOrDefault("affectedService", "unknown");
            @SuppressWarnings("unchecked")
            List<String> reasons = (List<String>) payload.getOrDefault("reasons", List.of());

            // Find matching runbook
            String matchedKey = "default";
            for (String reason : reasons) {
                String lower = reason.toLowerCase();
                if (lower.contains("cpu")) { matchedKey = "high-cpu"; break; }
                if (lower.contains("memory") || lower.contains("mem")) { matchedKey = "high-memory"; break; }
                if (lower.contains("error") || lower.contains("status") || lower.contains("http")) { matchedKey = "error-rate"; break; }
            }

            List<RunbookStep> steps = runbooks.getOrDefault(matchedKey, runbooks.get("default"));
            log.info("Executing runbook '{}' for incident {} on {} ({} steps)",
                    matchedKey, incidentId, serviceName, steps.size());

            for (RunbookStep step : steps) {
                log.info("  Runbook step: {} on {} with {}", step.action(), step.target(), step.params());
                // In a real system, this would invoke actual remediation actions
            }

            // Publish runbook.trigger event
            Map<String, Object> runbookEvent = Map.of(
                    "incidentId", incidentId,
                    "runbook", matchedKey,
                    "serviceName", serviceName,
                    "steps", steps.stream().map(s -> Map.of("action", s.action(), "target", s.target(), "params", s.params())).toList(),
                    "status", "EXECUTED",
                    "timestamp", System.currentTimeMillis()
            );
            kafkaTemplate.send("runbook.trigger", incidentId, objectMapper.writeValueAsString(runbookEvent));
            log.info("Runbook '{}' executed for incident {}", matchedKey, incidentId);

        } catch (Exception e) {
            log.error("Failed to execute runbook", e);
        }
    }
}