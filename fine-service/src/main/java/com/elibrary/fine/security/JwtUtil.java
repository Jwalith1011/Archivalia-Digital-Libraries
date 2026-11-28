package com.elibrary.fine.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.Date;

@Component
public class JwtUtil {

    private static final int MIN_SECRET_BYTES = 32;

    @Value("${jwt.secret:}")
    private String secret;

    @PostConstruct
    public void validateSecret() {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("JWT_SECRET is missing. Set the JWT_SECRET environment variable (minimum 32 bytes for HS256).");
        }
        if (secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("JWT_SECRET is too weak. It must be at least 32 bytes (256 bits) for HS256.");
        }
    }

    private Key getSigningKey() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public Claims extractAndValidateClaims(String token) {
        Claims claims = Jwts.parserBuilder()
                .setSigningKey(getSigningKey())
                .build()
                .parseClaimsJws(token)
                .getBody();

        Date expiration = claims.getExpiration();
        if (expiration == null || expiration.before(new Date())) {
            throw new IllegalArgumentException("JWT token has expired");
        }

        Object userIdObj = claims.get("userId");
        String userId = userIdObj != null ? String.valueOf(userIdObj).trim() : "";
        String username = claims.getSubject() != null ? claims.getSubject().trim() : "";
        Object roleObj = claims.get("role");
        String role = roleObj != null ? String.valueOf(roleObj).trim() : "";

        if (userId.isEmpty() || username.isEmpty() || role.isEmpty()) {
            throw new IllegalArgumentException("JWT token is missing required identity claims");
        }

        long parsedUserId = Long.parseLong(userId);
        if (parsedUserId <= 0) {
            throw new IllegalArgumentException("JWT token contains an invalid userId claim");
        }

        String normalizedRole = role.startsWith("ROLE_") ? role : "ROLE_" + role.toUpperCase();
        if ("ROLE_SERVICE".equals(normalizedRole)) {
            Object tokenType = claims.get("tokenType");
            if (!"SERVICE".equals(tokenType)) {
                throw new IllegalArgumentException("Service JWT missing required tokenType=SERVICE claim");
            }
        }

        return claims;
    }
}
