package com.blastradius.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "error_budget_snapshots")
public class ErrorBudgetSnapshot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String serviceName;

    /** Total allowed error budget (seconds of downtime allowed) */
    private double totalBudgetSeconds;

    /** Consumed error budget in seconds */
    private double consumedSeconds;

    /** Remaining budget as percentage (0-100) */
    private double remainingPercent;

    /** Number of violations in the current window */
    private int violationCount;

    /** Total requests in the current window */
    private long totalRequests;

    /** Timestamp of this snapshot */
    @Column(nullable = false)
    private Instant snapshotTime;

    /** Window start for this calculation */
    @Column(nullable = false)
    private Instant windowStart;

    /** Window end for this calculation */
    @Column(nullable = false)
    private Instant windowEnd;

    public ErrorBudgetSnapshot() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getServiceName() { return serviceName; }
    public void setServiceName(String serviceName) { this.serviceName = serviceName; }

    public double getTotalBudgetSeconds() { return totalBudgetSeconds; }
    public void setTotalBudgetSeconds(double totalBudgetSeconds) { this.totalBudgetSeconds = totalBudgetSeconds; }

    public double getConsumedSeconds() { return consumedSeconds; }
    public void setConsumedSeconds(double consumedSeconds) { this.consumedSeconds = consumedSeconds; }

    public double getRemainingPercent() { return remainingPercent; }
    public void setRemainingPercent(double remainingPercent) { this.remainingPercent = remainingPercent; }

    public int getViolationCount() { return violationCount; }
    public void setViolationCount(int violationCount) { this.violationCount = violationCount; }

    public long getTotalRequests() { return totalRequests; }
    public void setTotalRequests(long totalRequests) { this.totalRequests = totalRequests; }

    public Instant getSnapshotTime() { return snapshotTime; }
    public void setSnapshotTime(Instant snapshotTime) { this.snapshotTime = snapshotTime; }

    public Instant getWindowStart() { return windowStart; }
    public void setWindowStart(Instant windowStart) { this.windowStart = windowStart; }

    public Instant getWindowEnd() { return windowEnd; }
    public void setWindowEnd(Instant windowEnd) { this.windowEnd = windowEnd; }
}
