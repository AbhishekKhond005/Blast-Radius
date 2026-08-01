package com.blastradius.controller;

import com.blastradius.entity.ErrorBudgetSnapshot;
import com.blastradius.entity.SlaObjective;
import com.blastradius.repository.ErrorBudgetSnapshotRepository;
import com.blastradius.repository.SlaObjectiveRepository;
import com.blastradius.service.ErrorBudgetCalculator;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/sla")
public class SlaController {

    private final SlaObjectiveRepository slaRepo;
    private final ErrorBudgetSnapshotRepository budgetRepo;
    private final ErrorBudgetCalculator budgetCalculator;

    public SlaController(SlaObjectiveRepository slaRepo,
                         ErrorBudgetSnapshotRepository budgetRepo,
                         ErrorBudgetCalculator budgetCalculator) {
        this.slaRepo = slaRepo;
        this.budgetRepo = budgetRepo;
        this.budgetCalculator = budgetCalculator;
    }

    // ========== SLO CRUD ==========

    @GetMapping("/objectives")
    public ResponseEntity<List<SlaObjective>> getAllObjectives() {
        return ResponseEntity.ok(slaRepo.findAll());
    }

    @GetMapping("/objectives/{serviceName}")
    public ResponseEntity<SlaObjective> getObjective(@PathVariable String serviceName) {
        return slaRepo.findByServiceName(serviceName)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/objectives")
    public ResponseEntity<SlaObjective> createObjective(@RequestBody SlaObjective objective) {
        if (slaRepo.findByServiceName(objective.getServiceName()).isPresent()) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.ok(slaRepo.save(objective));
    }

    @PutMapping("/objectives/{serviceName}")
    public ResponseEntity<SlaObjective> updateObjective(@PathVariable String serviceName,
                                                         @RequestBody SlaObjective updated) {
        return slaRepo.findByServiceName(serviceName)
                .map(existing -> {
                    existing.setTargetAvailability(updated.getTargetAvailability());
                    existing.setWindowDays(updated.getWindowDays());
                    existing.setOwner(updated.getOwner());
                    return ResponseEntity.ok(slaRepo.save(existing));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/objectives/{serviceName}")
    public ResponseEntity<Void> deleteObjective(@PathVariable String serviceName) {
        if (slaRepo.findByServiceName(serviceName).isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        slaRepo.findByServiceName(serviceName).ifPresent(slaRepo::delete);
        return ResponseEntity.noContent().build();
    }

    // ========== Error Budget ==========

    @GetMapping("/budget/{serviceName}")
    public ResponseEntity<ErrorBudgetSnapshot> getBudget(@PathVariable String serviceName) {
        return budgetRepo.findTopByServiceNameOrderBySnapshotTimeDesc(serviceName)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/budget/{serviceName}/history")
    public ResponseEntity<List<ErrorBudgetSnapshot>> getBudgetHistory(@PathVariable String serviceName) {
        return ResponseEntity.ok(budgetRepo.findByServiceNameOrderBySnapshotTimeDesc(serviceName));
    }

    @PostMapping("/budget/{serviceName}/recalculate")
    public ResponseEntity<ErrorBudgetSnapshot> recalculateBudget(@PathVariable String serviceName) {
        return slaRepo.findByServiceName(serviceName)
                .map(slo -> ResponseEntity.ok(budgetCalculator.recalculate(slo)))
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/healthz")
    public ResponseEntity<Map<String, String>> healthz() {
        return ResponseEntity.ok(Map.of("status", "UP"));
    }
}
