package com.elibrary.borrow.client;

import com.elibrary.borrow.security.JwtUtil;
import feign.RequestInterceptor;
import feign.RequestTemplate;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.HttpHeaders;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class BookClientAuthConfigTest {

    @Test
    void fineClient_usesServiceAuthConfiguration() {
        FeignClient annotation = FineClient.class.getAnnotation(FeignClient.class);
        assertNotNull(annotation);
        assertEquals("FINE-SERVICE", annotation.name());
        assertTrue(Arrays.asList(annotation.configuration()).contains(BookClientAuthConfig.class));
    }

    @Test
    void feignInterceptor_attachesValidServiceJwtNotUserJwt() {
        JwtUtil jwtUtil = new JwtUtil();
        ReflectionTestUtils.setField(jwtUtil, "secret", "TestOnlySharedServiceJwtSecretAtLeast32BytesLong12345");
        ReflectionTestUtils.setField(jwtUtil, "serviceName", "borrow-service");
        jwtUtil.validateSecret();

        BookClientAuthConfig config = new BookClientAuthConfig();
        RequestInterceptor interceptor = config.bookServiceAuthInterceptor(jwtUtil);

        RequestTemplate template = new RequestTemplate();
        interceptor.apply(template);

        assertTrue(template.headers().containsKey(HttpHeaders.AUTHORIZATION));
        String authHeader = template.headers().get(HttpHeaders.AUTHORIZATION).iterator().next();
        assertTrue(authHeader.startsWith("Bearer "));

        String token = authHeader.substring(7);
        Claims claims = jwtUtil.extractAndValidateClaims(token);
        assertEquals("ROLE_SERVICE", claims.get("role"));
        assertEquals("SERVICE", claims.get("tokenType"));
        assertEquals("borrow-service", claims.getSubject());
        assertEquals(999999L, Long.parseLong(String.valueOf(claims.get("userId"))));
    }
}
