package com.blastradius.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
@EnableScheduling
public class ChaosGenerator {

    private static final Logger log = LoggerFactory.getLogger(ChaosGenerator.class);
    private final ObjectMapper objectMapper;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final AtomicBoolean active = new AtomicBoolean(false);
    private final Random random = new Random();

    private final List<String> services = List.of(
            "api-gateway", "auth-service", "service-registry",
            "telemetry-ingestion", "anomaly-detection", "incident-orchestration",
            "escalation-notification", "war-room"
    );

    private String currentScenario = "normal";

    public ChaosGenerator(ObjectMapper objectMapper, KafkaTemplate<String, String> kafkaTemplate) {
        this.objectMapper = objectMapper;
        this.kafkaTemplate = kafkaTemplate;
    }

    public Map<String, Object> start(String scenario) {
        currentScenario = scenario != null ? scenario : "normal";
        active.set(true);
        log.info("Chaos generator started with scenario: {}", currentScenario);
        return Map.of("status", "started", "scenario", currentScenario);
    }

    public Map<String, Object> stop() {
        active.set(false);
        log.info("Chaos generator stopped");
        return Map.of("status", "stopped");
    }

    public boolean isActive() { return active.get(); }
    public String getCurrentScenario() { return currentScenario; }

    @Scheduled(fixedRate = 5000) // Every 5 seconds
    public void generateHeartbeat() {
        if (!active.get()) return;

        String service = services.get(random.nextInt(services.size()));
        boolean injectFailure = false;

        if ("failure".equals(currentScenario)) {
            injectFailure = random.nextDouble() < 0.3; // 30% failure rate
        } else if ("degraded".equals(currentScenario)) {
            injectFailure = random.nextDouble() < 0.1; // 10% failure rate
        } else if ("chaos".equals(currentScenario)) {
            injectFailure = random.nextDouble() < 0.5; // 50% failure rate
        }

        int responseTime = injectFailure ? 3000 + random.nextInt(2000) : 50 + random.nextInt(200);
        int statusCode = injectFailure ? 500 + random.nextInt(100) : 200;
        double cpu = injectFailure ? 0.7 + random.nextDouble() * 0.3 : 0.1 + random.nextDouble() * 0.4;
        double memory = injectFailure ? 0.8 + random.nextDouble() * 0.2 : 0.2 + random.nextDouble() * 0.3;

        Map<String, Object> heartbeat = Map.of(
                "serviceName", service,
                "endpoint", "/api/" + service.replace("-", ".") + "/health",
                "responseTimeMs", responseTime,
                "statusCode", statusCode,
                "cpuUsage", Math.round(cpu * 100.0) / 100.0,
                "memoryUsage", Math.round(memory * 100.0) / 100.0,
                "timestamp", Instant.now().toEpochMilli()
        );

        try {
            kafkaTemplate.send("metrics.raw", service, objectMapper.writeValueAsString(heartbeat));
            log.debug("Chaos heartbeat sent for {} (failure={})", service, injectFailure);
        } catch (Exception e) {
            log.warn("Failed to send chaos heartbeat: {}", e.getMessage());
        }
    }
}