package com.blastradius.service;

import com.blastradius.entity.ErrorBudgetSnapshot;
import com.blastradius.entity.SlaObjective;
import com.blastradius.repository.ErrorBudgetSnapshotRepository;
import com.blastradius.repository.SlaObjectiveRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;

@Service
public class MetricsConsumer {

    private static final Logger log = LoggerFactory.getLogger(MetricsConsumer.class);

    private final SlaObjectiveRepository slaRepo;
    private final ErrorBudgetSnapshotRepository budgetRepo;
    private final ObjectMapper objectMapper;
    private final ErrorBudgetCalculator budgetCalculator;

    public MetricsConsumer(SlaObjectiveRepository slaRepo,
                           ErrorBudgetSnapshotRepository budgetRepo,
                           ObjectMapper objectMapper,
                           ErrorBudgetCalculator budgetCalculator) {
        this.slaRepo = slaRepo;
        this.budgetRepo = budgetRepo;
        this.objectMapper = objectMapper;
        this.budgetCalculator = budgetCalculator;
    }

    /**
     * Consume raw metrics from telemetry ingestion.
     * If the metric indicates a failure (status >= 500 or response time > SLO),
     * increment the consumed error budget for that service.
     */
    @KafkaListener(topics = "metrics.raw", groupId = "sla-error-budget-group")
    public void consumeMetric(String message) {
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> metric = objectMapper.readValue(message, Map.class);
            String serviceName = (String) metric.getOrDefault("serviceName", "unknown");
            int statusCode = (int) metric.getOrDefault("statusCode", 200);
            double responseTimeMs = metric.containsKey("responseTimeMs")
                    ? ((Number) metric.get("responseTimeMs")).doubleValue() : 0.0;

            // Check if we have an SLO for this service
            Optional<SlaObjective> sloOpt = slaRepo.findByServiceName(serviceName);
            if (sloOpt.isEmpty()) {
                return; // No SLO configured for this service
            }

            SlaObjective slo = sloOpt.get();

            // Determine if this metric counts as an error
            boolean isError = statusCode >= 500 || responseTimeMs > (1000.0 / slo.getTargetAvailability());

            if (!isError) {
                return;
            }

            // Update the latest budget snapshot
            Optional<ErrorBudgetSnapshot> latestOpt = budgetRepo
                    .findTopByServiceNameOrderBySnapshotTimeDesc(serviceName);

            Instant now = Instant.now();
            Instant windowStart = now.minus(Duration.ofDays(slo.getWindowDays()));

            ErrorBudgetSnapshot snapshot;
            if (latestOpt.isPresent() && latestOpt.get().getWindowStart().equals(windowStart)) {
                snapshot = latestOpt.get();
            } else {
                // No valid snapshot exists; recalculate from scratch
                budgetCalculator.recalculate(slo);
                snapshot = budgetRepo
                        .findTopByServiceNameOrderBySnapshotTimeDesc(serviceName)
                        .orElseGet(() -> {
                            ErrorBudgetSnapshot s = new ErrorBudgetSnapshot();
                            s.setServiceName(serviceName);
                            s.setTotalBudgetSeconds(Duration.ofDays(slo.getWindowDays()).getSeconds()
                                    * (1.0 - slo.getTargetAvailability()));
                            s.setWindowStart(windowStart);
                            s.setWindowEnd(now);
                            return s;
                        });
            }

            // Estimate consumed time: use response time as consumed budget if it's an error
            double consumedIncrease = isError ? Math.min(responseTimeMs / 1000.0, 1.0) : 0.0;

            snapshot.setConsumedSeconds(snapshot.getConsumedSeconds() + consumedIncrease);
            snapshot.setViolationCount(snapshot.getViolationCount() + 1);
            snapshot.setTotalRequests(snapshot.getTotalRequests() + 1);

            double totalBudget = snapshot.getTotalBudgetSeconds();
            snapshot.setRemainingPercent(totalBudget > 0
                    ? Math.max(0.0, ((totalBudget - snapshot.getConsumedSeconds()) / totalBudget) * 100.0)
                    : 0.0);
            snapshot.setSnapshotTime(now);

            budgetRepo.save(snapshot);

            log.debug("Budget updated for {}: {}s / {}s consumed ({} violations)",
                    serviceName,
                    String.format("%.2f", snapshot.getConsumedSeconds()),
                    String.format("%.2f", totalBudget),
                    snapshot.getViolationCount());

        } catch (Exception e) {
            log.warn("Failed to process metric for error budget: {}", e.getMessage());
        }
    }
}
