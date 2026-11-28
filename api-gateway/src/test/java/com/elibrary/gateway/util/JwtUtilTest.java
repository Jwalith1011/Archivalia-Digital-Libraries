package com.elibrary.gateway.util;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

class JwtUtilTest {

    @Test
    void validateSecret_missingOrBlank_throwsIllegalStateException() {
        JwtUtil utilNull = new JwtUtil();
        ReflectionTestUtils.setField(utilNull, "secret", null);
        IllegalStateException exNull = assertThrows(IllegalStateException.class, utilNull::validateSecret);
        assertTrue(exNull.getMessage().contains("JWT_SECRET is missing"));

        JwtUtil utilBlank = new JwtUtil();
        ReflectionTestUtils.setField(utilBlank, "secret", "");
        IllegalStateException exBlank = assertThrows(IllegalStateException.class, utilBlank::validateSecret);
        assertTrue(exBlank.getMessage().contains("JWT_SECRET is missing"));
    }

    @Test
    void validateSecret_tooShort_throwsIllegalStateExceptionWithoutLeakingSecret() {
        String weakSecret = "short-key";
        JwtUtil util = new JwtUtil();
        ReflectionTestUtils.setField(util, "secret", weakSecret);

        IllegalStateException ex = assertThrows(IllegalStateException.class, util::validateSecret);
        assertTrue(ex.getMessage().contains("too weak"));
        assertFalse(ex.getMessage().contains(weakSecret));
    }

    @Test
    void validateSecret_strongSecret_succeeds() {
        JwtUtil util = new JwtUtil();
        ReflectionTestUtils.setField(util, "secret", "TestOnlyStrongGatewaySecretAtLeast32BytesLongForHS256!");
        assertDoesNotThrow(util::validateSecret);
    }
}
