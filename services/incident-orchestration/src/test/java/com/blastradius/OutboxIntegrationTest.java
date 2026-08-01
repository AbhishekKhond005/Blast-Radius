package com.blastradius;

import com.blastradius.entity.OutboxEvent;
import com.blastradius.entity.OutboxEvent.OutboxStatus;
import com.blastradius.repository.OutboxEventRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration test verifying the transactional outbox pattern.
 * Uses Testcontainers for PostgreSQL and Kafka.
 */
@SpringBootTest
@Testcontainers
class OutboxIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("testdb")
            .withUsername("test")
            .withPassword("test");

    @Container
    static KafkaContainer kafka = new KafkaContainer(
            DockerImageName.parse("confluentinc/cp-kafka:7.7.0"))
            .withKraft()
            .withEmbeddedZookeeper()
            .withStartupTimeout(Duration.ofMinutes(2));

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
    }

    @Autowired
    private OutboxEventRepository outboxRepository;

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;

    @Test
    void testOutboxPersistence() {
        // Write an event to the outbox
        OutboxEvent event = new OutboxEvent(
                "test.topic",
                "test-key",
                "{\"message\": \"hello from test\"}"
        );
        outboxRepository.save(event);

        assertNotNull(event.getId(), "Outbox event should have an ID after save");
        assertEquals(OutboxStatus.PENDING, event.getStatus(), "New event should be PENDING");

        // Verify it can be read back
        List<OutboxEvent> pending = outboxRepository.findByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING);
        assertFalse(pending.isEmpty(), "Should have pending outbox events");
        assertTrue(pending.stream().anyMatch(e -> e.getId().equals(event.getId())),
                "Saved event should appear in pending list");
    }

    @Test
    void testKafkaConnectivity() throws Exception {
        // Verify Kafka is reachable by sending a test message
        kafkaTemplate.send("test.connectivity", "key", "value")
                .get(10, TimeUnit.SECONDS);
        // If we get here, the send succeeded
        assertTrue(true, "Kafka send completed without exception");
    }

    @Test
    void testOutboxEventStatusTransitions() {
        // Create a PENDING event
        OutboxEvent event = new OutboxEvent(
                "test.status",
                "status-key",
                "{\"status\": \"test\"}"
        );
        event = outboxRepository.save(event);
        assertEquals(OutboxStatus.PENDING, event.getStatus());

        // Transition to PUBLISHING
        event.setStatus(OutboxStatus.PUBLISHING);
        outboxRepository.save(event);

        OutboxEvent retrieved = outboxRepository.findById(event.getId()).orElseThrow();
        assertEquals(OutboxStatus.PUBLISHING, retrieved.getStatus());

        // Transition to SENT
        event.setStatus(OutboxStatus.SENT);
        event.setPublishedAt(java.time.Instant.now());
        outboxRepository.save(event);

        retrieved = outboxRepository.findById(event.getId()).orElseThrow();
        assertEquals(OutboxStatus.SENT, retrieved.getStatus());
        assertNotNull(retrieved.getPublishedAt(), "Published timestamp should be set");
    }
}
