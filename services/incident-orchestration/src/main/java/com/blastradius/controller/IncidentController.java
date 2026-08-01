package com.blastradius.controller;

import com.blastradius.dto.IncidentRequest;
import com.blastradius.dto.IncidentResponse;
import com.blastradius.model.Incident;
import com.blastradius.repository.IncidentRepository;
import com.blastradius.service.IncidentService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/incidents")
public class IncidentController {

    private final IncidentService incidentService;
    private final IncidentRepository incidentRepository;

    public IncidentController(IncidentService incidentService, IncidentRepository incidentRepository) {
        this.incidentService = incidentService;
        this.incidentRepository = incidentRepository;
    }

    @PostMapping
    public ResponseEntity<IncidentResponse> createIncident(@RequestBody IncidentRequest request) {
        Incident incident = incidentService.createIncident(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(IncidentResponse.fromEntity(incident));
    }

    @GetMapping
    public ResponseEntity<List<IncidentResponse>> getAllIncidents(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long orgId) {
        List<Incident> incidents;
        if (status != null && orgId != null) {
            incidents = incidentRepository.findByStatusAndOrgId(status.toUpperCase(), orgId);
        } else if (status != null) {
            incidents = incidentRepository.findByStatus(status.toUpperCase());
        } else if (orgId != null) {
            incidents = incidentRepository.findByOrgId(orgId);
        } else {
            incidents = incidentRepository.findAll();
        }
        return ResponseEntity.ok(incidents.stream().map(IncidentResponse::fromEntity).toList());
    }

    @GetMapping("/{id}")
    public ResponseEntity<IncidentResponse> getIncident(@PathVariable Long id) {
        return incidentRepository.findById(id)
                .map(i -> ResponseEntity.ok(IncidentResponse.fromEntity(i)))
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/{id}/acknowledge")
    public ResponseEntity<IncidentResponse> acknowledge(@PathVariable Long id) {
        return incidentService.acknowledgeIncident(id)
                .map(i -> ResponseEntity.ok(IncidentResponse.fromEntity(i)))
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/{id}/resolve")
    public ResponseEntity<IncidentResponse> resolve(@PathVariable Long id) {
        return incidentService.resolveIncident(id)
                .map(i -> ResponseEntity.ok(IncidentResponse.fromEntity(i)))
                .orElse(ResponseEntity.notFound().build());
    }
}