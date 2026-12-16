package com.northbridge.notification;

import org.junit.jupiter.api.Test;
import org.springframework.boot.availability.ApplicationAvailability;
import org.springframework.boot.availability.LivenessState;
import org.springframework.boot.availability.ReadinessState;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class HealthControllerTest {

    @Test
    void distinguishesDrainingFromProcessFailureAndDoesNotExposeDetails() {
        var availability = mock(ApplicationAvailability.class);
        var health = new HealthController(availability);
        when(availability.getLivenessState()).thenReturn(LivenessState.CORRECT);
        when(availability.getReadinessState()).thenReturn(ReadinessState.REFUSING_TRAFFIC);
        assertEquals(200, health.live().getStatusCode().value());
        assertEquals(503, health.ready().getStatusCode().value());
        assertNull(health.ready().getBody());
        when(availability.getReadinessState()).thenReturn(ReadinessState.ACCEPTING_TRAFFIC);
        assertEquals(200, health.ready().getStatusCode().value());
        when(availability.getLivenessState()).thenReturn(LivenessState.BROKEN);
        assertEquals(503, health.live().getStatusCode().value());
    }
}
