package com.northbridge.auth.controller;

import com.northbridge.auth.util.JwtUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("local")
class AuthControllerIntegrationTest {

    @Autowired
    private JwtUtil jwt;

    @Test
    void issuesAndValidatesTheExistingTokenContract() {
        String token = jwt.generateToken(42L, "customer@example.test");
        assertTrue(jwt.isTokenValid(token));
        assertEquals(42L, jwt.getUserIdFromToken(token));
        assertEquals("customer@example.test", jwt.getEmailFromToken(token));
        assertFalse(jwt.isTokenValid("invalid"));
    }
}

