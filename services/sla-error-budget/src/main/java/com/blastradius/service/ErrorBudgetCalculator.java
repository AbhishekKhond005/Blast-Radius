package com.blastradius.service;

import com.blastradius.entity.ErrorBudgetSnapshot;
import com.blastradius.entity.SlaObjective;
import com.blastradius.repository.ErrorBudgetSnapshotRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;

@Service
public class ErrorBudgetCalculator {

    private static final Logger log = LoggerFactory.getLogger(ErrorBudgetCalculator.class);

    private final ErrorBudgetSnapshotRepository budgetRepo;

    public ErrorBudgetCalculator(ErrorBudgetSnapshotRepository budgetRepo) {
        this.budgetRepo = budgetRepo;
    }

    /**
     * Recalculate the error budget for a given SLO.
     * The total budget = window duration * (1 - targetAvailability).
     * Consumed budget is estimated based on the latest snapshot or fresh.
     */
    public ErrorBudgetSnapshot recalculate(SlaObjective slo) {
        Instant now = Instant.now();
        Instant windowStart = now.minus(Duration.ofDays(slo.getWindowDays()));

        // Total allowed downtime in seconds over the window
        long windowSeconds = Duration.ofDays(slo.getWindowDays()).getSeconds();
        double totalBudget = windowSeconds * (1.0 - slo.getTargetAvailability());

        // Get previous snapshot to carry forward consumed budget
        ErrorBudgetSnapshot previous = budgetRepo
                .findTopByServiceNameOrderBySnapshotTimeDesc(slo.getServiceName())
                .orElse(null);

        double consumedSeconds = 0.0;
        int violationCount = 0;
        long totalRequests = 0;

        if (previous != null) {
            // Carry forward from last snapshot if within the same window
            if (previous.getWindowStart().equals(windowStart)) {
                consumedSeconds = previous.getConsumedSeconds();
                violationCount = previous.getViolationCount();
                totalRequests = previous.getTotalRequests();
            }
        }

        double remainingPercent = totalBudget > 0
                ? Math.max(0.0, ((totalBudget - consumedSeconds) / totalBudget) * 100.0)
                : 0.0;

        ErrorBudgetSnapshot snapshot = new ErrorBudgetSnapshot();
        snapshot.setServiceName(slo.getServiceName());
        snapshot.setTotalBudgetSeconds(totalBudget);
        snapshot.setConsumedSeconds(consumedSeconds);
        snapshot.setRemainingPercent(remainingPercent);
        snapshot.setViolationCount(violationCount);
        snapshot.setTotalRequests(totalRequests);
        snapshot.setSnapshotTime(now);
        snapshot.setWindowStart(windowStart);
        snapshot.setWindowEnd(now);

        ErrorBudgetSnapshot saved = budgetRepo.save(snapshot);

        log.info("Error budget recalculated for {}: {}s / {}s consumed ({}% remaining)",
                slo.getServiceName(),
                String.format("%.2f", consumedSeconds),
                String.format("%.2f", totalBudget),
                String.format("%.1f", remainingPercent));

        return saved;
    }
}
