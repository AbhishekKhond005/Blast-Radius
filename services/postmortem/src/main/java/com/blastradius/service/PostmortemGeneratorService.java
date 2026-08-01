package com.blastradius.service;

import com.blastradius.entity.PostmortemReport;
import com.blastradius.repository.PostmortemReportRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class PostmortemGeneratorService {

    private static final Logger log = LoggerFactory.getLogger(PostmortemGeneratorService.class);
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z")
            .withZone(ZoneId.of("UTC"));

    private final PostmortemReportRepository repository;
    private final ObjectMapper objectMapper;
    private final KafkaTemplate<String, String> kafkaTemplate;

    public PostmortemGeneratorService(PostmortemReportRepository repository,
                                      ObjectMapper objectMapper,
                                      KafkaTemplate<String, String> kafkaTemplate) {
        this.repository = repository;
        this.objectMapper = objectMapper;
        this.kafkaTemplate = kafkaTemplate;
    }

    @KafkaListener(topics = "postmortem.generate", groupId = "postmortem-group")
    public void consumePostmortemRequest(String message) {
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> payload = objectMapper.readValue(message, Map.class);
            String incidentId = (String) payload.getOrDefault("incidentId", "unknown");

            log.info("Postmortem generation requested for incident: {}", incidentId);

            // Check if report already exists
            Optional<PostmortemReport> existing = repository.findByIncidentId(incidentId);
            PostmortemReport report = existing.orElseGet(() -> {
                PostmortemReport r = new PostmortemReport();
                r.setIncidentId(incidentId);
                return r;
            });

            // Extract incident data from payload
            report.setTitle((String) payload.getOrDefault("title", "Incident " + incidentId));
            report.setServiceName((String) payload.getOrDefault("serviceName", "unknown"));
            report.setSeverity((String) payload.getOrDefault("severity", "info"));
            report.setStatus("generated");

            // Store timeline events if present
            Object timelineObj = payload.get("timelineEvents");
            if (timelineObj != null) {
                report.setTimelineJson(objectMapper.writeValueAsString(timelineObj));
            } else {
                report.setTimelineJson("[]");
            }

            // Store blast radius data if present
            Object brObj = payload.get("blastRadius");
            if (brObj != null) {
                report.setBlastRadiusJson(objectMapper.writeValueAsString(brObj));
            } else {
                report.setBlastRadiusJson("{}");
            }

            // Generate the markdown report
            String markdown = generateMarkdown(report, payload);
            report.setReportMarkdown(markdown);

            repository.save(report);
            log.info("Postmortem report generated for incident: {}", incidentId);

        } catch (Exception e) {
            log.warn("Failed to generate postmortem report: {}", e.getMessage());
        }
    }

    private String generateMarkdown(PostmortemReport report, Map<String, Object> payload) {
        StringBuilder md = new StringBuilder();

        md.append("# Postmortem Report\n\n");
        md.append("**Incident ID:** ").append(report.getIncidentId()).append("\n\n");
        md.append("**Generated:** ").append(FORMATTER.format(Instant.now())).append("\n\n");
        md.append("---\n\n");

        // Summary
        md.append("## Summary\n\n");
        md.append("| Field | Value |\n");
        md.append("|-------|-------|\n");
        md.append("| **Title** | ").append(escapeMd(report.getTitle())).append(" |\n");
        md.append("| **Service** | ").append(escapeMd(report.getServiceName())).append(" |\n");
        md.append("| **Severity** | ").append(escapeMd(report.getSeverity())).append(" |\n");
        md.append("| **Status** | ").append(escapeMd(report.getStatus())).append(" |\n");
        md.append("\n");

        // Blast Radius
        String brJson = report.getBlastRadiusJson();
        if (brJson != null && !brJson.isEmpty() && !brJson.equals("{}")) {
            md.append("## Blast Radius Analysis\n\n");
            try {
                @SuppressWarnings("unchecked")
                Map<String, Object> br = objectMapper.readValue(brJson, Map.class);
                md.append("```json\n");
                md.append(objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(br));
                md.append("\n```\n\n");
            } catch (Exception e) {
                md.append("_Blast radius data unavailable._\n\n");
            }
        }

        // Timeline
        String tlJson = report.getTimelineJson();
        if (tlJson != null && !tlJson.isEmpty() && !tlJson.equals("[]")) {
            md.append("## Incident Timeline\n\n");
            try {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> events = objectMapper.readValue(tlJson, List.class);
                md.append("| Timestamp | Event |\n");
                md.append("|-----------|-------|\n");
                for (Map<String, Object> event : events) {
                    String ts = event.containsKey("timestamp")
                            ? escapeMd(String.valueOf(event.get("timestamp"))) : "-";
                    String desc = event.containsKey("description")
                            ? escapeMd(String.valueOf(event.get("description"))) : "-";
                    md.append("| ").append(ts).append(" | ").append(desc).append(" |\n");
                }
                md.append("\n");
            } catch (Exception e) {
                md.append("_Timeline data unavailable._\n\n");
            }
        }

        // Root Cause
        @SuppressWarnings("unchecked")
        List<String> reasons = (List<String>) payload.getOrDefault("reasons", List.of());
        if (!reasons.isEmpty()) {
            md.append("## Root Cause Analysis\n\n");
            for (String reason : reasons) {
                md.append("- ").append(escapeMd(reason)).append("\n");
            }
            md.append("\n");
        }

        // Metadata
        md.append("---\n\n");
        md.append("_Report auto-generated by BlastRadius Postmortem Service_\n");

        return md.toString();
    }

    private String escapeMd(String text) {
        if (text == null) return "";
        return text.replace("|", "\\|");
    }
}
