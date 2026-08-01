package com.blastradius.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "timeline_events")
public class TimelineEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long incidentId;

    @Column(nullable = false)
    private String eventType;

    @Column(length = 2000)
    private String message;

    private String actor;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public TimelineEvent() {}

    public TimelineEvent(Long incidentId, String eventType, String message, String actor) {
        this.incidentId = incidentId;
        this.eventType = eventType;
        this.message = message;
        this.actor = actor;
    }

    public Long getId() { return id; }
    public Long getIncidentId() { return incidentId; }
    public String getEventType() { return eventType; }
    public String getMessage() { return message; }
    public String getActor() { return actor; }
    public Instant getCreatedAt() { return createdAt; }
}