package com.blastradius.controller;

import com.blastradius.entity.PostmortemReport;
import com.blastradius.repository.PostmortemReportRepository;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/postmortems")
public class PostmortemController {

    private final PostmortemReportRepository repository;

    public PostmortemController(PostmortemReportRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    public ResponseEntity<List<PostmortemReport>> getAllReports() {
        return ResponseEntity.ok(repository.findAllByOrderByCreatedAtDesc());
    }

    @GetMapping("/{id}")
    public ResponseEntity<PostmortemReport> getReport(@PathVariable UUID id) {
        return repository.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/incident/{incidentId}")
    public ResponseEntity<PostmortemReport> getReportByIncident(@PathVariable String incidentId) {
        return repository.findByIncidentId(incidentId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping(value = "/{id}/markdown", produces = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<String> getReportMarkdown(@PathVariable UUID id) {
        return repository.findById(id)
                .map(r -> ResponseEntity.ok(r.getReportMarkdown()))
                .orElse(ResponseEntity.notFound().build());
    }
}
