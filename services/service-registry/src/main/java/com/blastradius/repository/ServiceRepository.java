package com.blastradius.repository;

import com.blastradius.model.ServiceEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ServiceRepository extends JpaRepository<ServiceEntity, Long> {
    Optional<ServiceEntity> findByName(String name);
    boolean existsByName(String name);
    List<ServiceEntity> findByOrgId(Long orgId);
}