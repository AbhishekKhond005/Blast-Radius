package com.blastradius.repository;

import com.blastradius.model.Incident;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface IncidentRepository extends JpaRepository<Incident, Long> {
    List<Incident> findByStatus(String status);
    List<Incident> findByAffectedService(String affectedService);
    List<Incident> findBySeverityLessThanEqual(int severity);
    List<Incident> findByOrgId(Long orgId);
    List<Incident> findByStatusAndOrgId(String status, Long orgId);
    Optional<Incident> findByCorrelationKey(String correlationKey);
    Optional<Incident> findByAffectedServiceAndStatus(String affectedService, String status);
}