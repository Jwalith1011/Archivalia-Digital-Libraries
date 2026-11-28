package com.elibrary.borrow.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

@Component
public class JwtUtil {

    private static final int MIN_SECRET_BYTES = 32;
    private static final long SERVICE_TOKEN_TTL_MS = 60_000L;
    private static final long SERVICE_PRINCIPAL_ID = 999999L;

    @Value("${jwt.secret:}")
    private String secret;

    @Value("${spring.application.name:borrow-service}")
    private String serviceName;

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

        return claims;
    }

    public String generateServiceToken() {
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", SERVICE_PRINCIPAL_ID);
        claims.put("role", "ROLE_SERVICE");
        claims.put("tokenType", "SERVICE");

        Date now = new Date();
        Date expiry = new Date(now.getTime() + SERVICE_TOKEN_TTL_MS);

        return Jwts.builder()
                .setClaims(claims)
                .setSubject(serviceName != null && !serviceName.isBlank() ? serviceName : "borrow-service")
                .setIssuedAt(now)
                .setExpiration(expiry)
                .signWith(getSigningKey(), SignatureAlgorithm.HS256)
                .compact();
    }
}
