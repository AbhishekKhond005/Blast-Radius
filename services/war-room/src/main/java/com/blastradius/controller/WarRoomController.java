package com.blastradius.controller;

import com.blastradius.dto.TimelineEventResponse;
import com.blastradius.model.TimelineEvent;
import com.blastradius.repository.TimelineEventRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/war-room")
public class WarRoomController {

    private final TimelineEventRepository timelineEventRepository;

    public WarRoomController(TimelineEventRepository timelineEventRepository) {
        this.timelineEventRepository = timelineEventRepository;
    }

    @GetMapping("/{incidentId}/timeline")
    public ResponseEntity<List<TimelineEventResponse>> getTimeline(
            @PathVariable Long incidentId,
            @RequestParam(required = false) Long since) {
        List<TimelineEvent> events;
        if (since != null) {
            events = timelineEventRepository
                    .findByIncidentIdAndIdGreaterThanOrderByCreatedAtAsc(incidentId, since);
        } else {
            events = timelineEventRepository.findByIncidentIdOrderByCreatedAtAsc(incidentId);
        }
        return ResponseEntity.ok(events.stream().map(TimelineEventResponse::fromEntity).toList());
    }

    @PostMapping("/events")
    public ResponseEntity<TimelineEventResponse> addEvent(@RequestBody Map<String, Object> body) {
        Long incidentId = Long.valueOf(body.get("incidentId").toString());
        String eventType = (String) body.get("eventType");
        String message = (String) body.get("message");
        String actor = (String) body.getOrDefault("actor", "system");

        TimelineEvent event = new TimelineEvent(incidentId, eventType, message, actor);
        event = timelineEventRepository.save(event);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(TimelineEventResponse.fromEntity(event));
    }
}