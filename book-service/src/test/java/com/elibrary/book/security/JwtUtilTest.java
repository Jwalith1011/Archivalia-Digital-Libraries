package com.elibrary.book.security;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

class JwtUtilTest {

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
    void validateSecret_strongSecret_succeeds() {
        JwtUtil util = new JwtUtil();
        ReflectionTestUtils.setField(util, "secret", "TestOnlyBookServiceJwtSecretKeyAtLeast32BytesLong12345");
        assertDoesNotThrow(util::validateSecret);
    }
}
