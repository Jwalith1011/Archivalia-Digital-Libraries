package com.elibrary.fine.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class JwtUtilTest {

    private static final String TEST_SECRET = "TestOnlyFineServiceJwtSecretKeyAtLeast32BytesLong12345";

    @Test
    void validateSecret_missingOrBlank_throwsIllegalStateException() {
        JwtUtil utilNull = new JwtUtil();
        ReflectionTestUtils.setField(utilNull, "secret", null);
        assertThrows(IllegalStateException.class, utilNull::validateSecret);

        JwtUtil utilBlank = new JwtUtil();
        ReflectionTestUtils.setField(utilBlank, "secret", "  ");
        assertThrows(IllegalStateException.class, utilBlank::validateSecret);
    }

    @Test
    void validateSecret_tooShort_throwsIllegalStateExceptionWithoutLeakingSecret() {
        String weakSecret = "too-short";
        JwtUtil util = new JwtUtil();
        ReflectionTestUtils.setField(util, "secret", weakSecret);

        IllegalStateException ex = assertThrows(IllegalStateException.class, util::validateSecret);
        assertTrue(ex.getMessage().contains("too weak"));
        assertFalse(ex.getMessage().contains(weakSecret));
    }

    @Test
    void serviceRoleToken_withoutTokenTypeService_isRejected() {
        JwtUtil util = new JwtUtil();
        ReflectionTestUtils.setField(util, "secret", TEST_SECRET);
        util.validateSecret();

        Key key = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", 999999L);
        claims.put("role", "ROLE_SERVICE");
        // Missing tokenType=SERVICE

        String token = Jwts.builder()
                .setClaims(claims)
                .setSubject("borrow-service")
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();

        assertThrows(IllegalArgumentException.class, () -> util.extractAndValidateClaims(token));
    }
}
