package com.blastradius.controller;

import com.blastradius.dto.HeartbeatRequest;
import com.blastradius.service.KafkaProducerService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@RestController
@RequestMapping("/api/telemetry")
public class TelemetryController {

    private static final Logger log = LoggerFactory.getLogger(TelemetryController.class);
    private final KafkaProducerService kafkaProducerService;
    private final ConcurrentHashMap<String, CopyOnWriteArrayList<HeartbeatRequest>> heartbeats = new ConcurrentHashMap<>();

    public TelemetryController(KafkaProducerService kafkaProducerService) {
        this.kafkaProducerService = kafkaProducerService;
    }

    @PostMapping("/heartbeat")
    public ResponseEntity<Map<String, Object>> ingestHeartbeat(@RequestBody HeartbeatRequest request) {
        log.info("Heartbeat received from service '{}' - status: {}, responseTime: {}ms",
                request.getServiceName(), request.getStatusCode(), request.getResponseTimeMs());

        heartbeats.computeIfAbsent(request.getServiceName(), k -> new CopyOnWriteArrayList<>())
                .add(request);

        // Publish to Kafka for event-driven processing
        kafkaProducerService.publishMetricsRaw(Map.of(
                "serviceName", request.getServiceName(),
                "endpoint", request.getEndpoint() != null ? request.getEndpoint() : "",
                "responseTimeMs", request.getResponseTimeMs(),
                "statusCode", request.getStatusCode(),
                "cpuUsage", request.getCpuUsage(),
                "memoryUsage", request.getMemoryUsage(),
                "timestamp", request.getTimestamp() > 0 ? request.getTimestamp() : Instant.now().toEpochMilli()
        ));

        return ResponseEntity.ok(Map.of(
                "received", true,
                "service", request.getServiceName(),
                "timestamp", Instant.now().toString()
        ));
    }
}
