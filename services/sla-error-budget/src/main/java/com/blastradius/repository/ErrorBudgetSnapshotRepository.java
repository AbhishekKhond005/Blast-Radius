package com.blastradius.repository;

import com.blastradius.entity.ErrorBudgetSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ErrorBudgetSnapshotRepository extends JpaRepository<ErrorBudgetSnapshot, Long> {
    Optional<ErrorBudgetSnapshot> findTopByServiceNameOrderBySnapshotTimeDesc(String serviceName);
    List<ErrorBudgetSnapshot> findByServiceNameOrderBySnapshotTimeDesc(String serviceName);
}
