package com.northbridge.auth.util;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class JwtUtilTest {

    @Test
    void rejectsMissingOrShortSigningKeyOutsideLocal() {
        var env = new MockEnvironment();
        assertThrows(IllegalStateException.class, () -> new JwtUtil("", 60000, env));
        assertThrows(IllegalStateException.class, () -> new JwtUtil("x", 60000, env));
    }

    @Test
    void explicitSecretWorksAcrossReplicasAndLocalFallbackDoesNot() {
        var env = new MockEnvironment();
        String shared = UUID.randomUUID().toString();
        String token = new JwtUtil(shared, 60000, env).generateToken(1L, "user@example.test");
        assertTrue(new JwtUtil(shared, 60000, env).isTokenValid(token));
        env.setActiveProfiles("local");
        var first = new JwtUtil("", 60000, env);
        var second = new JwtUtil("", 60000, env);
        assertFalse(second.isTokenValid(first.generateToken(1L, "user@example.test")));
    }
}
