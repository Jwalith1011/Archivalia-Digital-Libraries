package com.elibrary.gateway.filter;

import com.elibrary.gateway.util.JwtUtil;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class AuthenticationFilterTest {

    private static final String TEST_SECRET = "TestOnlyGatewaySecretKeyForUnitTestingAtLeast32BytesLong1234";

    private JwtUtil jwtUtil;
    private AuthenticationFilter filter;

    @BeforeEach
    void setUp() {
        jwtUtil = new JwtUtil();
        ReflectionTestUtils.setField(jwtUtil, "secret", TEST_SECRET);
        filter = new AuthenticationFilter(jwtUtil);
    }

    private String createToken(Long userId, String username, String role, long expirationOffsetMs) {
        Key key = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        Map<String, Object> claims = new HashMap<>();
        if (userId != null) {
            claims.put("userId", userId);
        }
        if (role != null) {
            claims.put("role", role);
        }
        Date now = new Date();
        return Jwts.builder()
                .setClaims(claims)
                .setSubject(username)
                .setIssuedAt(now)
                .setExpiration(new Date(now.getTime() + expirationOffsetMs))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }

    @Test
    void studentJwtWithSpoofedAdminHeader_replacesHeaderWithTrustedRoleStudent() {
        String token = createToken(10L, "student1", "ROLE_STUDENT", 60_000);
        MockServerHttpRequest request = MockServerHttpRequest.get("/books")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header("X-User-Role", "ROLE_ADMIN")
                .build();

        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();
        GatewayFilterChain chain = ex -> {
            forwarded.set(ex);
            return Mono.empty();
        };

        GatewayFilter gatewayFilter = filter.apply(new AuthenticationFilter.Config());
        gatewayFilter.filter(exchange, chain).block();

        assertNotNull(forwarded.get());
        HttpHeaders outHeaders = forwarded.get().getRequest().getHeaders();
        assertEquals(List.of("ROLE_STUDENT"), outHeaders.get("X-User-Role"));
        assertEquals(List.of("10"), outHeaders.get("X-User-Id"));
        assertEquals(List.of("student1"), outHeaders.get("X-Username"));
    }

    @Test
    void studentJwtWithSpoofedUserId_replacesWithVerifiedJwtUserId() {
        String token = createToken(42L, "student42", "ROLE_STUDENT", 60_000);
        MockServerHttpRequest request = MockServerHttpRequest.get("/borrow/user/999")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header("X-User-Id", "999")
                .build();

        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();
        GatewayFilterChain chain = ex -> {
            forwarded.set(ex);
            return Mono.empty();
        };

        filter.apply(new AuthenticationFilter.Config()).filter(exchange, chain).block();

        assertNotNull(forwarded.get());
        HttpHeaders outHeaders = forwarded.get().getRequest().getHeaders();
        assertEquals(List.of("42"), outHeaders.get("X-User-Id"));
    }

    @Test
    void duplicateIncomingIdentityHeaders_areCompletelyRemovedAndReplacedWithSingleValues() {
        String token = createToken(7L, "student7", "ROLE_STUDENT", 60_000);
        MockServerHttpRequest request = MockServerHttpRequest.get("/books")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header("X-User-Id", "1", "2", "999")
                .header("X-User-Role", "ROLE_ADMIN", "ROLE_SUPER_ADMIN")
                .header("X-Username", "admin", "root")
                .build();

        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();
        GatewayFilterChain chain = ex -> {
            forwarded.set(ex);
            return Mono.empty();
        };

        filter.apply(new AuthenticationFilter.Config()).filter(exchange, chain).block();

        assertNotNull(forwarded.get());
        HttpHeaders outHeaders = forwarded.get().getRequest().getHeaders();
        assertEquals(1, outHeaders.get("X-User-Id").size());
        assertEquals("7", outHeaders.getFirst("X-User-Id"));
        assertEquals(1, outHeaders.get("X-User-Role").size());
        assertEquals("ROLE_STUDENT", outHeaders.getFirst("X-User-Role"));
        assertEquals(1, outHeaders.get("X-Username").size());
        assertEquals("student7", outHeaders.getFirst("X-Username"));
    }

    @Test
    void validAdminJwt_retainsRoleAdmin() {
        String token = createToken(2L, "admin", "ROLE_ADMIN", 60_000);
        MockServerHttpRequest request = MockServerHttpRequest.post("/books")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .build();

        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();
        GatewayFilterChain chain = ex -> {
            forwarded.set(ex);
            return Mono.empty();
        };

        filter.apply(new AuthenticationFilter.Config()).filter(exchange, chain).block();

        assertNotNull(forwarded.get());
        HttpHeaders outHeaders = forwarded.get().getRequest().getHeaders();
        assertEquals(List.of("ROLE_ADMIN"), outHeaders.get("X-User-Role"));
        assertEquals(List.of("2"), outHeaders.get("X-User-Id"));
    }

    @Test
    void invalidOrExpiredJwt_isRejectedWithUnauthorizedAndNotForwarded() {
        String expiredToken = createToken(1L, "student1", "ROLE_STUDENT", -60_000);
        MockServerHttpRequest expiredReq = MockServerHttpRequest.get("/books")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredToken)
                .build();
        MockServerWebExchange expiredEx = MockServerWebExchange.from(expiredReq);
        AtomicReference<Boolean> called = new AtomicReference<>(false);
        GatewayFilterChain chain = ex -> {
            called.set(true);
            return Mono.empty();
        };

        filter.apply(new AuthenticationFilter.Config()).filter(expiredEx, chain).block();
        assertEquals(HttpStatus.UNAUTHORIZED, expiredEx.getResponse().getStatusCode());
        assertFalse(called.get());

        MockServerHttpRequest badReq = MockServerHttpRequest.get("/books")
                .header(HttpHeaders.AUTHORIZATION, "Bearer invalid_token_123")
                .build();
        MockServerWebExchange badEx = MockServerWebExchange.from(badReq);
        filter.apply(new AuthenticationFilter.Config()).filter(badEx, chain).block();
        assertEquals(HttpStatus.UNAUTHORIZED, badEx.getResponse().getStatusCode());
        assertFalse(called.get());
        String badBody = badEx.getResponse().getBodyAsString().block();
        assertNotNull(badBody);
        assertTrue(badBody.contains("Unauthorized: Invalid or expired JWT token."));

        MockServerHttpRequest missingReq = MockServerHttpRequest.get("/books").build();
        MockServerWebExchange missingEx = MockServerWebExchange.from(missingReq);
        filter.apply(new AuthenticationFilter.Config()).filter(missingEx, chain).block();
        assertEquals(HttpStatus.UNAUTHORIZED, missingEx.getResponse().getStatusCode());
        assertFalse(called.get());

        MockServerHttpRequest emptyReq = MockServerHttpRequest.get("/books")
                .header(HttpHeaders.AUTHORIZATION, "Bearer ")
                .build();
        MockServerWebExchange emptyEx = MockServerWebExchange.from(emptyReq);
        filter.apply(new AuthenticationFilter.Config()).filter(emptyEx, chain).block();
        assertEquals(HttpStatus.UNAUTHORIZED, emptyEx.getResponse().getStatusCode());
        assertFalse(called.get());

        MockServerHttpRequest malformedHdrReq = MockServerHttpRequest.get("/books")
                .header(HttpHeaders.AUTHORIZATION, "invalid_token_123")
                .build();
        MockServerWebExchange malformedHdrEx = MockServerWebExchange.from(malformedHdrReq);
        filter.apply(new AuthenticationFilter.Config()).filter(malformedHdrEx, chain).block();
        assertEquals(HttpStatus.UNAUTHORIZED, malformedHdrEx.getResponse().getStatusCode());
        assertFalse(called.get());
    }

    @Test
    void jwtMissingIdentityClaims_isRejectedWithUnauthorizedAndNotForwarded() {
        String missingUserIdToken = createToken(null, "student1", "ROLE_STUDENT", 60_000);
        MockServerHttpRequest req1 = MockServerHttpRequest.get("/books")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + missingUserIdToken)
                .build();
        MockServerWebExchange ex1 = MockServerWebExchange.from(req1);
        AtomicReference<Boolean> called = new AtomicReference<>(false);
        GatewayFilterChain chain = ex -> {
            called.set(true);
            return Mono.empty();
        };

        filter.apply(new AuthenticationFilter.Config()).filter(ex1, chain).block();
        assertEquals(HttpStatus.UNAUTHORIZED, ex1.getResponse().getStatusCode());
        assertFalse(called.get());

        String missingRoleToken = createToken(1L, "student1", null, 60_000);
        MockServerHttpRequest req2 = MockServerHttpRequest.get("/books")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + missingRoleToken)
                .build();
        MockServerWebExchange ex2 = MockServerWebExchange.from(req2);
        filter.apply(new AuthenticationFilter.Config()).filter(ex2, chain).block();
        assertEquals(HttpStatus.UNAUTHORIZED, ex2.getResponse().getStatusCode());
        assertFalse(called.get());
    }
}
