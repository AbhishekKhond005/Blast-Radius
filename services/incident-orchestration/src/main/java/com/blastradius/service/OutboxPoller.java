package com.blastradius.service;

import com.blastradius.entity.OutboxEvent;
import com.blastradius.entity.OutboxEvent.OutboxStatus;
import com.blastradius.repository.OutboxEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Scheduled poller that reads pending outbox events and publishes them to Kafka.
 * Implements the transactional outbox pattern for reliable event publishing.
 */
@Service
public class OutboxPoller {

    private static final Logger log = LoggerFactory.getLogger(OutboxPoller.class);
    private static final int MAX_RETRIES = 5;
    private static final int BATCH_SIZE = 50;

    private final OutboxEventRepository outboxRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;

    public OutboxPoller(OutboxEventRepository outboxRepository,
                        KafkaTemplate<String, String> kafkaTemplate) {
        this.outboxRepository = outboxRepository;
        this.kafkaTemplate = kafkaTemplate;
    }

    /**
     * Polls every 2 seconds for pending outbox events.
     */
    @Scheduled(fixedDelay = 2000)
    @Transactional
    public void publishPendingEvents() {
        List<OutboxEvent> pending = outboxRepository.findByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING);
        if (pending.isEmpty()) return;

        log.debug("Outbox poller: {} pending events", pending.size());

        int published = 0;
        for (OutboxEvent event : pending) {
            if (published >= BATCH_SIZE) break;

            try {
                // Mark as publishing (to prevent duplicate processing)
                event.setStatus(OutboxStatus.PUBLISHING);
                outboxRepository.save(event);

                // Publish to Kafka
                kafkaTemplate.send(event.getTopic(), event.getKey(), event.getPayload())
                        .whenComplete((result, ex) -> {
                            if (ex == null) {
                                // Mark as sent
                                event.setStatus(OutboxStatus.SENT);
                                event.setPublishedAt(Instant.now());
                                outboxRepository.save(event);
                                log.debug("Outbox event {} published to {}", event.getId(), event.getTopic());
                            } else {
                                handleFailure(event, ex);
                            }
                        });
                published++;

            } catch (Exception e) {
                handleFailure(event, e);
            }
        }

        if (published > 0) {
            log.info("Outbox: published {} events, {} remaining", published, pending.size() - published);
        }
    }

    /**
     * Clean up old SENT events (keep only last 7 days).
     */
    @Scheduled(fixedDelay = 3600000) // every hour
    @Transactional
    public void cleanupOldEvents() {
        Instant cutoff = Instant.now().minusSeconds(7 * 24 * 3600);
        outboxRepository.deleteByStatusAndPublishedAtBefore(OutboxStatus.SENT, cutoff);
    }

    private void handleFailure(OutboxEvent event, Throwable ex) {
        event.setRetryCount(event.getRetryCount() + 1);
        if (event.getRetryCount() >= MAX_RETRIES) {
            event.setStatus(OutboxStatus.FAILED);
            log.warn("Outbox event {} failed after {} retries: {}", event.getId(), MAX_RETRIES, ex.getMessage());
        } else {
            event.setStatus(OutboxStatus.PENDING);
            log.warn("Outbox event {} publish failed (retry {}/{}): {}",
                    event.getId(), event.getRetryCount(), MAX_RETRIES, ex.getMessage());
        }
        outboxRepository.save(event);
    }
}
