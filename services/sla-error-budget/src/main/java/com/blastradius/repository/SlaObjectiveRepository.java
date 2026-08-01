package com.blastradius.repository;

import com.blastradius.entity.SlaObjective;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SlaObjectiveRepository extends JpaRepository<SlaObjective, Long> {
    Optional<SlaObjective> findByServiceName(String serviceName);
}
