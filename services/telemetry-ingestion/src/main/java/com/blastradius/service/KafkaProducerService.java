package com.blastradius.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class KafkaProducerService {

    private static final Logger log = LoggerFactory.getLogger(KafkaProducerService.class);
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public KafkaProducerService(KafkaTemplate<String, String> kafkaTemplate, ObjectMapper objectMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    public void publishMetricsRaw(Map<String, Object> payload) {
        try {
            String json = objectMapper.writeValueAsString(payload);
            kafkaTemplate.send("metrics.raw", payload.getOrDefault("serviceName", "unknown").toString(), json);
            log.debug("Published to metrics.raw: {}", payload.get("serviceName"));
        } catch (Exception e) {
            log.warn("Failed to publish metrics.raw: {}", e.getMessage());
        }
    }

    public void publish(String topic, String key, Object payload) {
        try {
            String json = objectMapper.writeValueAsString(payload);
            kafkaTemplate.send(topic, key, json);
            log.debug("Published to {}: {}", topic, key);
        } catch (Exception e) {
            log.warn("Failed to publish {}: {}", topic, e.getMessage());
        }
    }
}
