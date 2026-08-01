package com.blastradius.controller;

import com.blastradius.service.ChaosGenerator;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/chaos")
public class ChaosController {

    private final ChaosGenerator chaosGenerator;

    public ChaosController(ChaosGenerator chaosGenerator) {
        this.chaosGenerator = chaosGenerator;
    }

    @PostMapping("/start")
    public ResponseEntity<Map<String, Object>> start(@RequestParam(required = false) String scenario) {
        return ResponseEntity.ok(chaosGenerator.start(scenario));
    }

    @PostMapping("/stop")
    public ResponseEntity<Map<String, Object>> stop() {
        return ResponseEntity.ok(chaosGenerator.stop());
    }

    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> status() {
        return ResponseEntity.ok(Map.of(
                "active", chaosGenerator.isActive(),
                "scenario", chaosGenerator.getCurrentScenario()
        ));
    }
}