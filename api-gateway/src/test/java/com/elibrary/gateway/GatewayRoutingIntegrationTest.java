package com.elibrary.gateway;

import com.sun.net.httpserver.HttpServer;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "eureka.client.enabled=false",
                "spring.cloud.discovery.enabled=false",
                "jwt.secret=" + GatewayRoutingIntegrationTest.TEST_SECRET
        }
)
@AutoConfigureWebTestClient
class GatewayRoutingIntegrationTest {

    static final String TEST_SECRET = "TestOnlyGatewayIntegrationSecretKeyAtLeast32BytesLong1234";
    private static HttpServer mockBackend;
    private static int mockPort;

    @Autowired
    private WebTestClient webTestClient;

    @BeforeAll
    static void startMockBackend() throws IOException {
        mockBackend = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        mockPort = mockBackend.getAddress().getPort();

        mockBackend.createContext("/auth/login", exchange -> {
            byte[] body = "{\"message\":\"login ok\"}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(body);
            }
        });

        mockBackend.createContext("/auth/register", exchange -> {
            byte[] body = "{\"message\":\"register ok\"}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(201, body.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(body);
            }
        });

        mockBackend.createContext("/books", exchange -> {
            List<String> roles = exchange.getRequestHeaders().get("X-User-Role");
            List<String> userIds = exchange.getRequestHeaders().get("X-User-Id");
            String payload = String.format(
                    "{\"roles\":\"%s\",\"userIds\":\"%s\"}",
                    roles != null ? String.join(",", roles) : "",
                    userIds != null ? String.join(",", userIds) : ""
            );
            byte[] body = payload.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(body);
            }
        });

        mockBackend.start();
    }

    @AfterAll
    static void stopMockBackend() {
        if (mockBackend != null) {
            mockBackend.stop(0);
        }
    }

    @DynamicPropertySource
    static void overrideGatewayRoutes(DynamicPropertyRegistry registry) {
        String baseUrl = "http://127.0.0.1:" + mockPort;
        registry.add("spring.cloud.gateway.routes[0].id", () -> "auth-service");
        registry.add("spring.cloud.gateway.routes[0].uri", () -> baseUrl);
        registry.add("spring.cloud.gateway.routes[0].predicates[0]", () -> "Path=/auth/**");

        registry.add("spring.cloud.gateway.routes[1].id", () -> "book-service");
        registry.add("spring.cloud.gateway.routes[1].uri", () -> baseUrl);
        registry.add("spring.cloud.gateway.routes[1].predicates[0]", () -> "Path=/books/**");
        registry.add("spring.cloud.gateway.routes[1].filters[0]", () -> "AuthenticationFilter");
    }

    private String createToken(Long userId, String username, String role) {
        Key key = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", userId);
        claims.put("role", role);
        Date now = new Date();
        return Jwts.builder()
                .setClaims(claims)
                .setSubject(username)
                .setIssuedAt(now)
                .setExpiration(new Date(now.getTime() + 60_000))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }

    @Test
    void publicAuthRoutes_loginAndRegister_workWithoutJwt() {
        webTestClient.post().uri("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"username\":\"student1\",\"password\":\"pass\"}")
                .exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.message").isEqualTo("login ok");

        webTestClient.post().uri("/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"username\":\"student2\",\"email\":\"s2@univ.edu\",\"password\":\"pass123\"}")
                .exchange()
                .expectStatus().isCreated()
                .expectBody().jsonPath("$.message").isEqualTo("register ok");
    }

    @Test
    void protectedRoute_withSpoofedHeadersAndStudentJwt_forwardsOnlyVerifiedStudentClaims() {
        String token = createToken(15L, "student15", "ROLE_STUDENT");

        webTestClient.get().uri("/books")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header("X-User-Id", "1", "999")
                .header("X-User-Role", "ROLE_ADMIN", "ROLE_SUPER_ADMIN")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.roles").isEqualTo("ROLE_STUDENT")
                .jsonPath("$.userIds").isEqualTo("15");
    }

    @Test
    void protectedRoute_withInvalidJwt_returnsUnauthorized() {
        webTestClient.get().uri("/books")
                .header(HttpHeaders.AUTHORIZATION, "Bearer bad.token.value")
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void staticFrontend_servesStaffUserManagementUiAndHidesAdminRegistration() {
        webTestClient.get().uri("/")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .value(html -> {
                    org.junit.jupiter.api.Assertions.assertFalse(html.contains("id=\"regRole\""));
                    org.junit.jupiter.api.Assertions.assertTrue(html.contains("/auth/admin/users"));
                    org.junit.jupiter.api.Assertions.assertTrue(html.contains("handleAdminCreateUser"));
                    org.junit.jupiter.api.Assertions.assertTrue(html.contains("handleUpdateUserRole"));
                    org.junit.jupiter.api.Assertions.assertTrue(html.contains("inFlightActions"));
                    org.junit.jupiter.api.Assertions.assertTrue(html.contains("extractErrorMessage"));
                });
    }
}
