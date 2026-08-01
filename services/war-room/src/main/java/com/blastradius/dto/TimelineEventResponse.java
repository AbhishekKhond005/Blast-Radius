package com.blastradius.dto;

import com.blastradius.model.TimelineEvent;
import java.time.Instant;

public class TimelineEventResponse {
    private Long id;
    private Long incidentId;
    private String eventType;
    private String message;
    private String actor;
    private Instant createdAt;

    public TimelineEventResponse() {}

    public static TimelineEventResponse fromEntity(TimelineEvent event) {
        TimelineEventResponse resp = new TimelineEventResponse();
        resp.id = event.getId();
        resp.incidentId = event.getIncidentId();
        resp.eventType = event.getEventType();
        resp.message = event.getMessage();
        resp.actor = event.getActor();
        resp.createdAt = event.getCreatedAt();
        return resp;
    }

    public Long getId() { return id; }
    public Long getIncidentId() { return incidentId; }
    public String getEventType() { return eventType; }
    public String getMessage() { return message; }
    public String getActor() { return actor; }
    public Instant getCreatedAt() { return createdAt; }
}