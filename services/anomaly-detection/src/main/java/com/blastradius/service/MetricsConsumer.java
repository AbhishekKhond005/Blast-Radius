package com.blastradius.service;

import com.blastradius.dto.AnomalyCheckRequest;
import com.blastradius.dto.AnomalyCheckResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Map;

@Service
public class MetricsConsumer {

    private static final Logger log = LoggerFactory.getLogger(MetricsConsumer.class);
    private static final String SLIDING_WINDOW_KEY = "metrics:window:";
    private static final Duration WINDOW_DURATION = Duration.ofMinutes(5);

    private final ObjectMapper objectMapper;
    private final SeasonalAnomalyDetector seasonalAnomalyDetector;
    private final AnomalyDetector legacyDetector;
    private final StringRedisTemplate redisTemplate;
    private final KafkaTemplate<String, String> kafkaTemplate;

    public MetricsConsumer(ObjectMapper objectMapper,
                           SeasonalAnomalyDetector seasonalAnomalyDetector,
                           AnomalyDetector legacyDetector,
                           StringRedisTemplate redisTemplate,
                           KafkaTemplate<String, String> kafkaTemplate) {
        this.objectMapper = objectMapper;
        this.seasonalAnomalyDetector = seasonalAnomalyDetector;
        this.legacyDetector = legacyDetector;
        this.redisTemplate = redisTemplate;
        this.kafkaTemplate = kafkaTemplate;
    }

    @KafkaListener(topics = "metrics.raw", groupId = "anomaly-detection-group")
    public void consume(String message) {
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> payload = objectMapper.readValue(message, Map.class);
            String serviceName = (String) payload.getOrDefault("serviceName", "unknown");

            // Record in sliding window (Redis sorted set by timestamp)
            long now = System.currentTimeMillis();
            String windowKey = SLIDING_WINDOW_KEY + serviceName;
            redisTemplate.opsForZSet().add(windowKey, message, now);
            // Remove entries outside the window
            redisTemplate.opsForZSet().removeRangeByScore(windowKey, 0, now - WINDOW_DURATION.toMillis());

            // Count recent entries in window
            Long count = redisTemplate.opsForZSet().count(windowKey, 0, Long.MAX_VALUE);

            // Check for anomalies using seasonal/statistical model
            AnomalyCheckRequest request = new AnomalyCheckRequest();
            request.setServiceName(serviceName);
            request.setResponseTimeMs(((Number) payload.getOrDefault("responseTimeMs", 0)).intValue());
            request.setStatusCode(((Number) payload.getOrDefault("statusCode", 200)).intValue());
            request.setCpuUsage(((Number) payload.getOrDefault("cpuUsage", 0.0)).doubleValue());
            request.setMemoryUsage(((Number) payload.getOrDefault("memoryUsage", 0.0)).doubleValue());
            request.setTimestamp(now);

            // Primary: use seasonal/statistical detector
            AnomalyCheckResponse result = seasonalAnomalyDetector.check(request);

            // Fallback: also run legacy threshold check for comparison
            AnomalyCheckResponse legacyResult = legacyDetector.check(request);
            if (legacyResult.isAnomalous() && !result.isAnomalous()) {
                // Legacy detected something the statistical model missed (e.g. cold start)
                result = legacyResult;
            }

            if (result.isAnomalous()) {
                // Also flag if burst rate exceeds threshold
                if (count != null && count > 100) {
                    result.getReasons().add("Burst rate: " + count + " heartbeats in last " + WINDOW_DURATION.toMinutes() + "min");
                }

                String signalJson = objectMapper.writeValueAsString(Map.of(
                        "serviceName", serviceName,
                        "severity", result.getSeverity(),
                        "reasons", result.getReasons(),
                        "metrics", payload,
                        "windowCount", count != null ? count : 0,
                        "detector", result.isAnomalous() ? "seasonal+legacy" : "legacy",
                        "timestamp", now
                ));
                kafkaTemplate.send("signal.detected", serviceName, signalJson);
                log.info("Anomaly detected for {}: severity={}, reasons={}",
                        serviceName, result.getSeverity(), result.getReasons());
            }
        } catch (Exception e) {
            log.warn("Failed to process metrics.raw message: {}", e.getMessage());
        }
    }
}
