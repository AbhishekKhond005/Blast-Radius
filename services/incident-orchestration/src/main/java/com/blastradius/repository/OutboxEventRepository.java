package com.blastradius.repository;

import com.blastradius.entity.OutboxEvent;
import com.blastradius.entity.OutboxEvent.OutboxStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {

    List<OutboxEvent> findByStatusOrderByCreatedAtAsc(OutboxStatus status);

    List<OutboxEvent> findByStatusAndCreatedAtBefore(OutboxStatus status, Instant before);

    void deleteByStatusAndPublishedAtBefore(OutboxStatus status, Instant before);
}
