                               package com.blastradius.config;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsWebFilter;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
public class GatewayConfig {

    @Bean
    public RouteLocator phase2Routes(RouteLocatorBuilder builder) {
        return builder.routes()
            .route("runbook-automation", r -> r
                .path("/api/runbooks/**")
                .uri("http://runbook-automation:8088"))
            .route("chaos-demo-generator", r -> r
                .path("/api/chaos/**")
                .uri("http://chaos-demo-generator:8090"))
            .route("war-room-ws", r -> r
                .path("/ws/**")
                .uri("http://war-room:8087"))
            .route("postmortem", r -> r
                .path("/api/postmortems/**")
                .uri("http://postmortem:8089"))
            .build();
    }

    @Bean
    public CorsWebFilter corsWebFilter() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(List.of("*"));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return new CorsWebFilter(source);
    }
}
