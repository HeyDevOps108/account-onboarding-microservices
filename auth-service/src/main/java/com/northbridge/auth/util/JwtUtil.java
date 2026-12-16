package com.northbridge.auth.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * JWT utility for generating and validating tokens
 */
@Component
@Slf4j
public class JwtUtil {

    private final SecretKey signingKey;
    private final long jwtExpirationMs;

    public JwtUtil(@Value("${auth.jwt.secret}") String secret,
                   @Value("${auth.jwt.expiration}") long jwtExpirationMs,
                   Environment environment) {
        if (jwtExpirationMs <= 0) {
            throw new IllegalStateException("AUTH_JWT_EXPIRATION must be positive (milliseconds)");
        }
        this.jwtExpirationMs = jwtExpirationMs;
        if (secret.isBlank() && environment.acceptsProfiles(Profiles.of("local"))) {
            signingKey = Jwts.SIG.HS256.key().build();
            log.warn("Using an ephemeral local JWT key. Restarting auth invalidates existing sessions.");
        } else {
            byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
            if (secret.isBlank() || secret.startsWith("<") || keyBytes.length < 32) {
                throw new IllegalStateException("AUTH_JWT_SECRET must contain at least 32 UTF-8 bytes");
            }
            signingKey = Keys.hmacShaKeyFor(keyBytes);
        }
    }

    /**
     * Generate JWT token for user
     */
    public String generateToken(Long userId, String email) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + jwtExpirationMs);

        return Jwts.builder()
                .subject(email)
                .claim("userId", userId)
                .issuedAt(now)
                .expiration(expiryDate)
                .signWith(signingKey)
                .compact();
    }

    /**
     * Get email from token
     */
    public String getEmailFromToken(String token) {
        Claims claims = getAllClaimsFromToken(token);
        return claims.getSubject();
    }

    /**
     * Get userId from token
     */
    public Long getUserIdFromToken(String token) {
        Claims claims = getAllClaimsFromToken(token);
        return claims.get("userId", Long.class);
    }

    /**
     * Check if token is valid
     */
    public boolean isTokenValid(String token) {
        try {
            getAllClaimsFromToken(token);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            log.debug("JWT rejected ({})", e.getClass().getSimpleName());
            return false;
        }
    }

    /**
     * Get all claims from token
     */
    private Claims getAllClaimsFromToken(String token) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /**
     * Get expiration time in milliseconds from token
     */
    public long getExpirationTimeMs() {
        return jwtExpirationMs;
    }
}
