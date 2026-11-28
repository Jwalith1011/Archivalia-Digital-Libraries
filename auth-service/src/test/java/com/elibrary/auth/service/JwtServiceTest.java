package com.elibrary.auth.service;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    @Test
    void validateSecret_missingOrBlank_throwsIllegalStateException() {
        JwtService serviceNull = new JwtService();
        ReflectionTestUtils.setField(serviceNull, "secret", null);
        IllegalStateException exNull = assertThrows(IllegalStateException.class, serviceNull::validateSecret);
        assertTrue(exNull.getMessage().contains("JWT_SECRET is missing"));

        JwtService serviceBlank = new JwtService();
        ReflectionTestUtils.setField(serviceBlank, "secret", "   ");
        IllegalStateException exBlank = assertThrows(IllegalStateException.class, serviceBlank::validateSecret);
        assertTrue(exBlank.getMessage().contains("JWT_SECRET is missing"));
    }

    @Test
    void validateSecret_tooShort_throwsIllegalStateExceptionWithoutLeakingSecret() {
        String weakSecret = "too-short-secret";
        JwtService service = new JwtService();
        ReflectionTestUtils.setField(service, "secret", weakSecret);

        IllegalStateException ex = assertThrows(IllegalStateException.class, service::validateSecret);
        assertTrue(ex.getMessage().contains("too weak"));
        assertFalse(ex.getMessage().contains(weakSecret));
    }

    @Test
    void validateSecret_strongSecret_succeeds() {
        JwtService service = new JwtService();
        ReflectionTestUtils.setField(service, "secret", "TestOnlyStrongSecretKeyAtLeast32BytesLongForHS256!");
        assertDoesNotThrow(service::validateSecret);
    }
}
