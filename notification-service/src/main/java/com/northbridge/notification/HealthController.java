package com.northbridge.notification;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.availability.ApplicationAvailability;
import org.springframework.boot.availability.LivenessState;
import org.springframework.boot.availability.ReadinessState;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/health")
@RequiredArgsConstructor
public class HealthController {

    private final ApplicationAvailability availability;

    @GetMapping("/live")
    public ResponseEntity<Void> live() {
        return ResponseEntity.status(availability.getLivenessState() == LivenessState.CORRECT ? 200 : 503).build();
    }

    @GetMapping("/ready")
    public ResponseEntity<Void> ready() {
        boolean ready = availability.getReadinessState() == ReadinessState.ACCEPTING_TRAFFIC;
        return ResponseEntity.status(ready ? 200 : 503).build();
    }
}
