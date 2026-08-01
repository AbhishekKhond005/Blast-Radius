package com.blastradius.service;

import org.neo4j.driver.Driver;
import org.neo4j.driver.Session;
import org.neo4j.driver.Values;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Implements the confidence-decay blast-radius traversal algorithm.
 *
 * Instead of naively marking every downstream dependency as "affected,"
 * it propagates impact across the graph with a decay factor per hop
 * and boosts the score using a historical co-occurrence matrix.
 *
 * This turns a static topology into a probabilistic estimate.
 */
@Service
public class BlastRadiusCalculator {

    private static final Logger log = LoggerFactory.getLogger(BlastRadiusCalculator.class);
    private static final double DEFAULT_DECAY_FACTOR = 0.5;
    private static final int MAX_DEPTH = 5;

    private final Driver neo4jDriver;
    private final boolean neo4jAvailable;

    public BlastRadiusCalculator(@Qualifier("neo4jDriver") Driver neo4jDriver) {
        this.neo4jDriver = neo4jDriver;
        boolean available = false;
        try (var session = neo4jDriver.session()) {
            session.run("RETURN 1").consume();
            available = true;
            log.info("Neo4j connected successfully");
        } catch (Exception e) {
            log.warn("Neo4j not available, falling back to PostgreSQL: {}", e.getMessage());
        }
        this.neo4jAvailable = available;
    }

    public boolean isNeo4jAvailable() {
        return neo4jAvailable;
    }

    /**
     * Computes confidence-weighted blast radius from a source service.
     *
     * @param sourceServiceName The service that has failed
     * @param maxDepth Maximum traversal depth
     * @param decayFactor Confidence decay per hop (0.0 - 1.0)
     * @return List of affected services with confidence scores, sorted by score descending
     */
    public List<AffectedServiceWithConfidence> computeBlastRadius(
            String sourceServiceName, int maxDepth, double decayFactor) {

        if (!neo4jAvailable) {
            log.warn("Neo4j unavailable, cannot compute confidence-weighted blast radius");
            return List.of();
        }

        int effectiveDepth = Math.min(maxDepth, MAX_DEPTH);
        double effectiveDecay = (decayFactor <= 0 || decayFactor > 1) ? DEFAULT_DECAY_FACTOR : decayFactor;

        try (var session = neo4jDriver.session()) {
            // BFS traversal with confidence computation
            // maxDepth is interpolated directly since Neo4j doesn't allow parameters in path patterns
            String query = "MATCH path = (source:Service {name: $sourceName})" +
                "-[:DEPENDS_ON*1.." + effectiveDepth + "]->(affected:Service) " +
                "WHERE source <> affected " +
                "WITH affected, length(path) AS depth, " +
                "reduce(conf = 1.0, r IN relationships(path) | conf * r.decayFactor) AS pathConfidence " +
                "WITH affected, min(depth) AS minDepth, max(pathConfidence) AS bestConfidence " +
                "RETURN affected.name AS name, affected.description AS description, " +
                "affected.owner AS owner, affected.status AS status, " +
                "minDepth AS depth, bestConfidence AS confidence " +
                "ORDER BY confidence DESC, depth ASC";

            var result = session.run(query,
                    Values.parameters("sourceName", sourceServiceName));

            List<AffectedServiceWithConfidence> services = new ArrayList<>();
            while (result.hasNext()) {
                var record = result.next();
                services.add(new AffectedServiceWithConfidence(
                        record.get("name").asString(),
                        record.get("description").asString(""),
                        record.get("owner").asString("unknown"),
                        record.get("status").asString("UNKNOWN"),
                        record.get("depth").asInt(),
                        record.get("confidence").asDouble()
                ));
            }

            // Apply historical co-occurrence boost if available
            applyCoOccurrenceBoost(session, sourceServiceName, services);

            services.sort((a, b) -> Double.compare(b.confidence, a.confidence));

            log.info("Blast radius computed for '{}': {} affected services (Neo4j)",
                    sourceServiceName, services.size());
            return services;

        } catch (Exception e) {
            log.warn("Neo4j blast radius query failed: {}", e.getMessage());
            return List.of();
        }
    }

    /**
     * Seeds the Neo4j graph from PostgreSQL data.
     * Called on startup to synchronize the graph database.
     */
    public void seedGraph(List<ServiceNode> services, List<DependencyEdge> dependencies) {
        if (!neo4jAvailable) return;

        try (var session = neo4jDriver.session()) {
            // Clear existing graph
            session.run("MATCH (n) DETACH DELETE n");

            // Create service nodes
            for (ServiceNode svc : services) {
                session.run(
                    "CREATE (s:Service {name: $name, description: $description, owner: $owner, status: $status})",
                    Values.parameters(
                        "name", svc.name,
                        "description", svc.description != null ? svc.description : "",
                        "owner", svc.owner != null ? svc.owner : "unknown",
                        "status", svc.status != null ? svc.status : "UNKNOWN"
                    )
                );
            }

            // Create dependency relationships with decay factor
            for (DependencyEdge dep : dependencies) {
                session.run(
                    """
                    MATCH (source:Service {name: $sourceName})
                    MATCH (target:Service {name: $targetName})
                    CREATE (source)-[:DEPENDS_ON {decayFactor: $decayFactor, type: $type}]->(target)
                    """,
                    Values.parameters(
                        "sourceName", dep.sourceName,
                        "targetName", dep.targetName,
                        "decayFactor", dep.type.equals("SYNC") ? 0.5 : 0.7,
                        "type", dep.type
                    )
                );
            }

            log.info("Neo4j graph seeded with {} services and {} dependencies",
                    services.size(), dependencies.size());
        } catch (Exception e) {
            log.warn("Failed to seed Neo4j graph: {}", e.getMessage());
        }
    }

    /**
     * Records a co-occurrence between two services in an incident.
     * This builds up the historical co-occurrence matrix over time.
     */
    public void recordCoOccurrence(String serviceA, String serviceB) {
        if (!neo4jAvailable) return;

        try (var session = neo4jDriver.session()) {
            session.run(
                """
                MATCH (a:Service {name: $serviceA})
                MATCH (b:Service {name: $serviceB})
                MERGE (a)-[r:CO_OCCURRED]-(b)
                ON CREATE SET r.count = 1
                ON MATCH SET r.count = r.count + 1
                """,
                Values.parameters("serviceA", serviceA, "serviceB", serviceB)
            );
        } catch (Exception e) {
            log.warn("Failed to record co-occurrence: {}", e.getMessage());
        }
    }

    private void applyCoOccurrenceBoost(Session session, String sourceName,
                                          List<AffectedServiceWithConfidence> services) {
        if (services.isEmpty()) return;

        try {
            String query = """
                MATCH (source:Service {name: $sourceName})-[r:CO_OCCURRED]-(affected:Service)
                RETURN affected.name AS name, r.count AS count
                """;

            var result = session.run(query, Values.parameters("sourceName", sourceName));

            Map<String, Integer> coCounts = new HashMap<>();
            while (result.hasNext()) {
                var record = result.next();
                coCounts.put(record.get("name").asString(), record.get("count").asInt());
            }

            // Boost confidence for services that have historically co-occurred
            for (AffectedServiceWithConfidence svc : services) {
                Integer count = coCounts.get(svc.name);
                if (count != null) {
                    // Boost: +0.1 per co-occurrence, capped at +0.3
                    double boost = Math.min(count * 0.1, 0.3);
                    svc.confidence = Math.min(svc.confidence + boost, 1.0);
                }
            }
        } catch (Exception e) {
            log.warn("Failed to apply co-occurrence boost: {}", e.getMessage());
        }
    }

    // --- Data classes ---

    public static class AffectedServiceWithConfidence {
        public final String name;
        public final String description;
        public final String owner;
        public final String status;
        public final int depth;
        public double confidence;

        public AffectedServiceWithConfidence(String name, String description, String owner,
                                              String status, int depth, double confidence) {
            this.name = name;
            this.description = description;
            this.owner = owner;
            this.status = status;
            this.depth = depth;
            this.confidence = confidence;
        }
    }

    public static class ServiceNode {
        public final String name;
        public final String description;
        public final String owner;
        public final String status;

        public ServiceNode(String name, String description, String owner, String status) {
            this.name = name;
            this.description = description;
            this.owner = owner;
            this.status = status;
        }
    }

    public static class DependencyEdge {
        public final String sourceName;
        public final String targetName;
        public final String type;

        public DependencyEdge(String sourceName, String targetName, String type) {
            this.sourceName = sourceName;
            this.targetName = targetName;
            this.type = type;
        }
    }
}
