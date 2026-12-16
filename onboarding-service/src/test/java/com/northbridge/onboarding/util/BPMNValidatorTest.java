package com.northbridge.onboarding.util;

import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

class BPMNValidatorTest {

    @Test
    void checksTheBundledWorkflowIncludingItsDeclineSubprocess() throws IOException {
        try (var resource = getClass().getResourceAsStream("/bpmn/current-account-onboarding.bpmn")) {
            assertNotNull(resource);
            var result = BPMNValidator.validate(resource);
            assertTrue(result.isValid, () -> result.errors.toString());
            assertEquals("current-account-onboarding", result.metadata.get("Process 1 ID"));
            assertEquals(2, result.metadata.get("User Tasks"));
        }
    }
}
