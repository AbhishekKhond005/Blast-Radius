package com.blastradius.service;

import com.blastradius.model.Dependency;
import com.blastradius.model.ServiceEntity;
import com.blastradius.repository.DependencyRepository;
import com.blastradius.repository.ServiceRepository;
import org.springframework.transaction.annotation.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Seeds the Neo4j graph database from PostgreSQL data on startup.
 * Runs only if Neo4j is available.
 */
@Service
public class GraphSeedService {

    private static final Logger log = LoggerFactory.getLogger(GraphSeedService.class);

    private final BlastRadiusCalculator calculator;
    private final ServiceRepository serviceRepository;
    private final DependencyRepository dependencyRepository;

    public GraphSeedService(BlastRadiusCalculator calculator,
                            ServiceRepository serviceRepository,
                            DependencyRepository dependencyRepository) {
        this.calculator = calculator;
        this.serviceRepository = serviceRepository;
        this.dependencyRepository = dependencyRepository;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void seedNeo4jFromPostgres() {
        if (!calculator.isNeo4jAvailable()) {
            log.info("Neo4j not available, skipping graph seed");
            return;
        }

        try {
            List<ServiceEntity> services = serviceRepository.findAll();
            List<Dependency> dependencies = dependencyRepository.findAll();

            List<BlastRadiusCalculator.ServiceNode> serviceNodes = services.stream()
                    .map(s -> new BlastRadiusCalculator.ServiceNode(
                            s.getName(), s.getDescription(), s.getOwner(), s.getStatus()))
                    .collect(Collectors.toList());

            List<BlastRadiusCalculator.DependencyEdge> dependencyEdges = dependencies.stream()
                    .map(d -> new BlastRadiusCalculator.DependencyEdge(
                            d.getSourceService().getName(),
                            d.getTargetService().getName(),
                            d.getType()))
                    .collect(Collectors.toList());

            calculator.seedGraph(serviceNodes, dependencyEdges);
            log.info("Graph seeded with {} services and {} dependencies",
                    serviceNodes.size(), dependencyEdges.size());

        } catch (Exception e) {
            log.warn("Failed to seed Neo4j graph: {}", e.getMessage());
        }
    }
}
