package com.blastradius.controller;

import com.blastradius.dto.DependencyRequest;
import com.blastradius.model.Dependency;
import com.blastradius.model.ServiceEntity;
import com.blastradius.repository.DependencyRepository;
import com.blastradius.repository.ServiceRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/dependencies")
public class DependencyController {

    private final DependencyRepository dependencyRepository;
    private final ServiceRepository serviceRepository;

    public DependencyController(DependencyRepository dependencyRepository,
                                 ServiceRepository serviceRepository) {
        this.dependencyRepository = dependencyRepository;
        this.serviceRepository = serviceRepository;
    }

    @PostMapping
    public ResponseEntity<?> createDependency(@RequestBody DependencyRequest request) {
        var sourceOpt = serviceRepository.findById(request.getSourceServiceId());
        var targetOpt = serviceRepository.findById(request.getTargetServiceId());

        if (sourceOpt.isEmpty() || targetOpt.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Source or target service not found"));
        }

        Dependency dep = new Dependency(sourceOpt.get(), targetOpt.get(), request.getType());
        dep = dependencyRepository.save(dep);
        return ResponseEntity.status(HttpStatus.CREATED).body(dep);
    }

    @GetMapping
    public ResponseEntity<List<Dependency>> getAllDependencies() {
        return ResponseEntity.ok(dependencyRepository.findAll());
    }

    @GetMapping("/by-source/{serviceId}")
    public ResponseEntity<List<Dependency>> getBySource(@PathVariable Long serviceId) {
        return ResponseEntity.ok(dependencyRepository.findBySourceServiceId(serviceId));
    }

    @GetMapping("/by-target/{serviceId}")
    public ResponseEntity<List<Dependency>> getByTarget(@PathVariable Long serviceId) {
        return ResponseEntity.ok(dependencyRepository.findByTargetServiceId(serviceId));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteDependency(@PathVariable Long id) {
        if (dependencyRepository.existsById(id)) {
            dependencyRepository.deleteById(id);
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.notFound().build();
    }
}