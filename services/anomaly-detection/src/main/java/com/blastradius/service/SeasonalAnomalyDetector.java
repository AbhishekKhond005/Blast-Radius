package com.blastradius.service;

import com.blastradius.dto.AnomalyCheckRequest;
import com.blastradius.dto.AnomalyCheckResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * Enhanced anomaly detector with seasonal/statistical model.
 *
 * Uses a Z-score approach with time-of-day seasonality:
 * - Maintains a sliding window of metrics per service per hour-of-day bucket
 * - Computes mean and standard deviation for each bucket
 * - Flags anomalies when values exceed mean +/- (zThreshold * stddev)
 * - Falls back to static thresholds when insufficient data exists
 */
@Service
public class SeasonalAnomalyDetector {

    private static final Logger log = LoggerFactory.getLogger(SeasonalAnomalyDetector.class);

    // Redis key prefixes
    private static final String BASELINE_PREFIX = "anomaly:baseline:";
    private static final String STATS_PREFIX = "anomaly:stats:";

    // Z-score threshold for anomaly detection (higher = less sensitive)
    private static final double Z_SCORE_THRESHOLD = 2.5;

    // Minimum data points before using statistical model
    private static final int MIN_SAMPLES = 10;

    // Baseline retention
    private static final Duration BASELINE_TTL = Duration.ofDays(7);

    private final StringRedisTemplate redisTemplate;

    // Fallback static thresholds from the original detector
    private static final int RESPONSE_TIME_THRESHOLD_MS = 2000;
    private static final int ERROR_STATUS_THRESHOLD = 500;
    private static final double CPU_THRESHOLD = 0.90;
    private static final double MEMORY_THRESHOLD = 0.95;

    public SeasonalAnomalyDetector(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /**
     * Check for anomalies using the seasonal/statistical model.
     */
    public AnomalyCheckResponse check(AnomalyCheckRequest request) {
        List<String> reasons = new ArrayList<>();
        int severity = 0;

        String serviceName = request.getServiceName();
        int hourBucket = getHourBucket();

        // Check each metric using statistical model
        severity += checkMetric(serviceName, hourBucket, "responseTimeMs",
                request.getResponseTimeMs(), RESPONSE_TIME_THRESHOLD_MS, reasons);
        severity += checkMetric(serviceName, hourBucket, "cpuUsage",
                (int) (request.getCpuUsage() * 100), (int) (CPU_THRESHOLD * 100), reasons);
        severity += checkMetric(serviceName, hourBucket, "memoryUsage",
                (int) (request.getMemoryUsage() * 100), (int) (MEMORY_THRESHOLD * 100), reasons);

        // Status code check (always use static threshold for HTTP errors)
        if (request.getStatusCode() >= ERROR_STATUS_THRESHOLD) {
            reasons.add("HTTP " + request.getStatusCode() + " error");
            severity += 2;
        }

        // Record this observation for future baselines
        recordObservation(serviceName, hourBucket, "responseTimeMs", request.getResponseTimeMs());
        recordObservation(serviceName, hourBucket, "cpuUsage", (int) (request.getCpuUsage() * 100));
        recordObservation(serviceName, hourBucket, "memoryUsage", (int) (request.getMemoryUsage() * 100));

        boolean anomalous = !reasons.isEmpty();
        return new AnomalyCheckResponse(anomalous, serviceName, Math.min(severity, 5), reasons);
    }

    /**
     * Check a single metric against statistical baseline + static fallback.
     * Returns severity contribution (0 or 1).
     */
    private int checkMetric(String serviceName, int hourBucket, String metricName,
                            int currentValue, int staticThreshold, List<String> reasons) {
        // Try statistical model first
        Double baseline = getBaseline(serviceName, hourBucket, metricName);
        Double stddev = getStddev(serviceName, hourBucket, metricName);
        Long sampleCount = getSampleCount(serviceName, hourBucket, metricName);

        if (baseline != null && stddev != null && sampleCount != null
                && sampleCount >= MIN_SAMPLES && stddev > 0) {
            double zScore = Math.abs((currentValue - baseline) / stddev);
            if (zScore > Z_SCORE_THRESHOLD) {
                double pctChange = baseline > 0
                        ? ((currentValue - baseline) / baseline) * 100.0 : 0;
                reasons.add(String.format("%s deviates %.1fσ from seasonal baseline " +
                                "(actual=%d, baseline=%.0f, %.0f%% change)",
                        metricName, zScore, currentValue, baseline, pctChange));
                return 1;
            }
        }

        // Fall back to static threshold
        if (currentValue > staticThreshold) {
            reasons.add(String.format("%s=%d exceeds static threshold=%d",
                    metricName, currentValue, staticThreshold));
            return 1;
        }

        return 0;
    }

    /**
     * Record an observation in the Redis time-series.
     * Uses hour-of-day bucketing to capture seasonality.
     */
    private void recordObservation(String serviceName, int hourBucket, String metricName, int value) {
        String key = BASELINE_PREFIX + serviceName + ":" + hourBucket + ":" + metricName;
        String statsKey = STATS_PREFIX + serviceName + ":" + hourBucket + ":" + metricName;

        // Add to running count list (recent observations)
        redisTemplate.opsForList().leftPush(key, String.valueOf(value));
        redisTemplate.opsForList().trim(key, 0, 999); // Keep last 1000
        redisTemplate.expire(key, BASELINE_TTL.getSeconds(), TimeUnit.SECONDS);

        // Recompute and cache stats
        List<String> values = redisTemplate.opsForList().range(key, 0, -1);
        if (values != null && !values.isEmpty()) {
            List<Double> numericValues = values.stream()
                    .map(Double::parseDouble)
                    .collect(Collectors.toList());

            double mean = computeMean(numericValues);
            double stddev = computeStddev(numericValues, mean);
            long count = numericValues.size();

            Map<String, String> stats = new HashMap<>();
            stats.put("mean", String.valueOf(mean));
            stats.put("stddev", String.valueOf(stddev));
            stats.put("count", String.valueOf(count));
            stats.put("lastUpdated", String.valueOf(Instant.now().toEpochMilli()));

            stats.forEach((k, v) ->
                    redisTemplate.opsForHash().put(statsKey, k, v));
            redisTemplate.expire(statsKey, BASELINE_TTL.getSeconds(), TimeUnit.SECONDS);
        }
    }

    private Double getBaseline(String serviceName, int hourBucket, String metricName) {
        String statsKey = STATS_PREFIX + serviceName + ":" + hourBucket + ":" + metricName;
        String mean = (String) redisTemplate.opsForHash().get(statsKey, "mean");
        return mean != null ? Double.parseDouble(mean) : null;
    }

    private Double getStddev(String serviceName, int hourBucket, String metricName) {
        String statsKey = STATS_PREFIX + serviceName + ":" + hourBucket + ":" + metricName;
        String stddev = (String) redisTemplate.opsForHash().get(statsKey, "stddev");
        return stddev != null ? Double.parseDouble(stddev) : null;
    }

    private Long getSampleCount(String serviceName, int hourBucket, String metricName) {
        String statsKey = STATS_PREFIX + serviceName + ":" + hourBucket + ":" + metricName;
        String count = (String) redisTemplate.opsForHash().get(statsKey, "count");
        return count != null ? Long.parseLong(count) : null;
    }

    /**
     * Get the hour-of-day bucket (0-23) for seasonal decomposition.
     */
    private int getHourBucket() {
        return ZonedDateTime.now(ZoneId.of("UTC")).getHour();
    }

    private double computeMean(List<Double> values) {
        return values.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
    }

    private double computeStddev(List<Double> values, double mean) {
        double variance = values.stream()
                .mapToDouble(v -> Math.pow(v - mean, 2))
                .average()
                .orElse(0.0);
        return Math.sqrt(variance);
    }
}
