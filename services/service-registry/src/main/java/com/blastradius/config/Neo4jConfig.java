package com.blastradius.config;

import org.neo4j.driver.AuthTokens;
import org.neo4j.driver.Config;
import org.neo4j.driver.Driver;
import org.neo4j.driver.GraphDatabase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

@Configuration
public class Neo4jConfig {

    private static final Logger log = LoggerFactory.getLogger(Neo4jConfig.class);

    @Value("${neo4j.uri:bolt://neo4j:7687}")
    private String uri;

    @Value("${neo4j.username:neo4j}")
    private String username;

    @Value("${neo4j.password:blastradius}")
    private String password;

    @Bean(name = "neo4jDriver")
    public Driver neo4jDriver() {
        try {
            Config config = Config.builder()
                    .withConnectionTimeout(5, TimeUnit.SECONDS)
                    .withMaxConnectionPoolSize(5)
                    .build();

            Driver driver = GraphDatabase.driver(uri, AuthTokens.basic(username, password), config);
            log.info("Neo4j driver created for {}", uri);
            return driver;
        } catch (Exception e) {
            log.warn("Failed to create Neo4j driver (will use PostgreSQL fallback): {}", e.getMessage());
            // Return a driver with minimal timeout that will fail gracefully at query time
            return GraphDatabase.driver(uri, AuthTokens.basic(username, password),
                    Config.builder().withConnectionTimeout(1, TimeUnit.SECONDS).build());
        }
    }
}
