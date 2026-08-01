package com.blastradius.repository;

import com.blastradius.entity.PostmortemReport;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PostmortemReportRepository extends JpaRepository<PostmortemReport, UUID> {
    Optional<PostmortemReport> findByIncidentId(String incidentId);
    List<PostmortemReport> findAllByOrderByCreatedAtDesc();
}
