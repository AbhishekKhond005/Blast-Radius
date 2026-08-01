package com.blastradius;

import com.blastradius.entity.OutboxEvent;
import com.blastradius.entity.OutboxEvent.OutboxStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for the OutboxEvent entity.
 * Verifies entity lifecycle and status transitions.
 */
class OutboxUnitTest {

    @Test
    void testOutboxEventCreation() {
        OutboxEvent event = new OutboxEvent("test.topic", "test-key", "{\"data\": \"test\"}");

        assertNull(event.getId(), "New event should not have an ID before persisting");
        assertEquals("test.topic", event.getTopic());
        assertEquals("test-key", event.getKey());
        assertEquals("{\"data\": \"test\"}", event.getPayload());
        assertEquals(OutboxStatus.PENDING, event.getStatus(), "New event should start as PENDING");
        assertEquals(0, event.getRetryCount(), "New event should have 0 retries");
    }

    @Test
    void testOutboxStatusTransitions() {
        OutboxEvent event = new OutboxEvent("topic", "key", "{}");

        // PENDING → PUBLISHING
        event.setStatus(OutboxStatus.PUBLISHING);
        assertEquals(OutboxStatus.PUBLISHING, event.getStatus());

        // PUBLISHING → SENT
        event.setStatus(OutboxStatus.SENT);
        event.setPublishedAt(Instant.now());
        assertEquals(OutboxStatus.SENT, event.getStatus());
        assertNotNull(event.getPublishedAt());
    }

    @Test
    void testOutboxRetryTracking() {
        OutboxEvent event = new OutboxEvent("topic", "key", "{}");

        assertEquals(0, event.getRetryCount());
        event.setRetryCount(1);
        assertEquals(1, event.getRetryCount());
        event.setRetryCount(5);
        assertEquals(5, event.getRetryCount());
    }

    @Test
    void testOutboxStatusEnumValues() {
        assertNotNull(OutboxStatus.valueOf("PENDING"));
        assertNotNull(OutboxStatus.valueOf("PUBLISHING"));
        assertNotNull(OutboxStatus.valueOf("SENT"));
        assertNotNull(OutboxStatus.valueOf("FAILED"));
    }
}
