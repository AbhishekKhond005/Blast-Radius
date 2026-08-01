package com.blastradius.controller;

import com.blastradius.dto.ServiceRequest;
import com.blastradius.dto.ServiceResponse;
import com.blastradius.model.ServiceEntity;
import com.blastradius.repository.ServiceRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/services")
public class ServiceController {

    private final ServiceRepository serviceRepository;

    public ServiceController(ServiceRepository serviceRepository) {
        this.serviceRepository = serviceRepository;
    }

    @PostMapping
    public ResponseEntity<ServiceResponse> registerService(@RequestBody ServiceRequest request) {
        if (serviceRepository.existsByName(request.getName())) {
            return ResponseEntity.badRequest().build();
        }
        ServiceEntity entity = new ServiceEntity(request.getName(), request.getDescription(), request.getOwner());
        entity.setOrgId(request.getOrgId());
        entity = serviceRepository.save(entity);
        return ResponseEntity.status(HttpStatus.CREATED).body(ServiceResponse.fromEntity(entity));
    }

    @GetMapping
    public ResponseEntity<List<ServiceResponse>> getAllServices(
            @RequestParam(required = false) Long orgId) {
        List<ServiceEntity> entities;
        if (orgId != null) {
            entities = serviceRepository.findByOrgId(orgId);
        } else {
            entities = serviceRepository.findAll();
        }
        List<ServiceResponse> services = entities.stream()
                .map(ServiceResponse::fromEntity)
                .toList();
        return ResponseEntity.ok(services);
    }

    @GetMapping("/{id}")
    public ResponseEntity<ServiceResponse> getService(@PathVariable Long id) {
        return serviceRepository.findById(id)
                .map(s -> ResponseEntity.ok(ServiceResponse.fromEntity(s)))
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/by-name/{name}")
    public ResponseEntity<ServiceResponse> getServiceByName(@PathVariable String name) {
        return serviceRepository.findByName(name)
                .map(s -> ResponseEntity.ok(ServiceResponse.fromEntity(s)))
                .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/{id}")
    public ResponseEntity<ServiceResponse> updateService(@PathVariable Long id,
                                                           @RequestBody ServiceRequest request) {
        return serviceRepository.findById(id)
                .map(entity -> {
                    entity.setName(request.getName());
                    entity.setDescription(request.getDescription());
                    entity.setOwner(request.getOwner());
                    entity.setOrgId(request.getOrgId());
                    return ResponseEntity.ok(ServiceResponse.fromEntity(serviceRepository.save(entity)));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ServiceResponse> updateStatus(@PathVariable Long id,
                                                         @RequestParam String status) {
        return serviceRepository.findById(id)
                .map(entity -> {
                    entity.setStatus(status);
                    return ResponseEntity.ok(ServiceResponse.fromEntity(serviceRepository.save(entity)));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteService(@PathVariable Long id) {
        if (serviceRepository.existsById(id)) {
            serviceRepository.deleteById(id);
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.notFound().build();
    }
}