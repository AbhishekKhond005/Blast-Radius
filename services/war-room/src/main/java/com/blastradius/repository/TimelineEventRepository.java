package com.blastradius.repository;

import com.blastradius.model.TimelineEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TimelineEventRepository extends JpaRepository<TimelineEvent, Long> {
    List<TimelineEvent> findByIncidentIdOrderByCreatedAtAsc(Long incidentId);
    List<TimelineEvent> findByIncidentIdAndIdGreaterThanOrderByCreatedAtAsc(Long incidentId, Long lastEventId);
}