package com.blastradius.repository;

import com.blastradius.model.Dependency;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface DependencyRepository extends JpaRepository<Dependency, Long> {

    List<Dependency> findBySourceServiceId(Long sourceServiceId);

    List<Dependency> findByTargetServiceId(Long targetServiceId);

    @Query(value = """
        WITH RECURSIVE blast_radius AS (
            -- Base: direct dependencies of the source service
            SELECT d.target_service_id AS service_id, 1 AS depth
            FROM dependencies d
            WHERE d.source_service_id = :serviceId

            UNION

            -- Recursive: dependencies of dependencies
            SELECT d.target_service_id, br.depth + 1
            FROM dependencies d
            INNER JOIN blast_radius br ON d.source_service_id = br.service_id
            WHERE br.depth < :maxDepth
        )
        SELECT DISTINCT s.id, s.name, s.description, s.owner, s.status, s.created_at,
               br.depth AS blast_depth
        FROM blast_radius br
        INNER JOIN services s ON s.id = br.service_id
        ORDER BY br.depth, s.name
        """, nativeQuery = true)
    List<Object[]> findBlastRadius(@Param("serviceId") Long serviceId,
                                   @Param("maxDepth") int maxDepth);
}