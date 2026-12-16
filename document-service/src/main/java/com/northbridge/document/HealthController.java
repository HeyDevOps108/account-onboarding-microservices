package com.northbridge.document;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.availability.ApplicationAvailability;
import org.springframework.boot.availability.LivenessState;
import org.springframework.boot.availability.ReadinessState;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.sql.SQLException;

@RestController
@RequestMapping("/health")
@RequiredArgsConstructor
public class HealthController {

    private final ApplicationAvailability availability;
    private final DataSource dataSource;
    private final DocumentStorage storage;

    @GetMapping("/live")
    public ResponseEntity<Void> live() {
        return ResponseEntity.status(availability.getLivenessState() == LivenessState.CORRECT ? 200 : 503).build();
    }

    @GetMapping("/ready")
    public ResponseEntity<Void> ready() {
        if (availability.getReadinessState() != ReadinessState.ACCEPTING_TRAFFIC || !storage.available()) {
            return ResponseEntity.status(503).build();
        }
        try (var connection = dataSource.getConnection()) {
            return ResponseEntity.status(connection.isValid(2) ? 200 : 503).build();
        } catch (SQLException unavailable) {
            return ResponseEntity.status(503).build();
        }
    }
}
