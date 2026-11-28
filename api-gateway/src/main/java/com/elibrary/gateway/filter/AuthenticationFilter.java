package com.elibrary.gateway.filter;

import com.elibrary.gateway.util.JwtUtil;
import io.jsonwebtoken.Claims;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;

@Component
public class AuthenticationFilter extends AbstractGatewayFilterFactory<AuthenticationFilter.Config> {

    private final JwtUtil jwtUtil;

    public AuthenticationFilter(JwtUtil jwtUtil) {
        super(Config.class);
        this.jwtUtil = jwtUtil;
    }

    public static class Config {
    }

    @Override
    public GatewayFilter apply(Config config) {
        return (exchange, chain) -> {
            ServerHttpRequest request = exchange.getRequest();

            if (!request.getHeaders().containsKey(HttpHeaders.AUTHORIZATION)) {
                return onError(exchange, "Missing Authorization Header. A valid JWT token is required.", HttpStatus.UNAUTHORIZED);
            }

            String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
            if (authHeader == null || !authHeader.startsWith("Bearer ")) {
                return onError(exchange, "Invalid Authorization Header format. Expected 'Bearer <token>'.", HttpStatus.UNAUTHORIZED);
            }

            String token = authHeader.substring(7).trim();
            if (token.isEmpty()) {
                return onError(exchange, "Unauthorized: Empty JWT Bearer token.", HttpStatus.UNAUTHORIZED);
            }

            ServerHttpRequest mutatedRequest;
            try {
                jwtUtil.validateToken(token);
                if (jwtUtil.isTokenExpired(token)) {
                    return onError(exchange, "JWT token has expired. Please log in again.", HttpStatus.UNAUTHORIZED);
                }

                Claims claims = jwtUtil.extractAllClaims(token);
                Object userIdObj = claims.get("userId");
                String userId = userIdObj != null ? String.valueOf(userIdObj).trim() : "";
                String username = claims.getSubject() != null ? claims.getSubject().trim() : "";
                Object roleObj = claims.get("role");
                String role = roleObj != null ? String.valueOf(roleObj).trim() : "";

                if (userId.isEmpty() || username.isEmpty() || role.isEmpty()) {
                    return onError(exchange, "Unauthorized: JWT token is missing required identity claims.", HttpStatus.UNAUTHORIZED);
                }

                try {
                    if (Long.parseLong(userId) <= 0) {
                        return onError(exchange, "Unauthorized: JWT token contains an invalid userId claim.", HttpStatus.UNAUTHORIZED);
                    }
                } catch (NumberFormatException nfe) {
                    return onError(exchange, "Unauthorized: JWT token contains a non-numeric userId claim.", HttpStatus.UNAUTHORIZED);
                }

                mutatedRequest = exchange.getRequest().mutate()
                        .headers(headers -> {
                            headers.remove("X-User-Id");
                            headers.remove("X-Username");
                            headers.remove("X-User-Role");
                            headers.set("X-User-Id", userId);
                            headers.set("X-Username", username);
                            headers.set("X-User-Role", role);
                        })
                        .build();
            } catch (Exception e) {
                return onError(exchange, "Unauthorized: Invalid or expired JWT token.", HttpStatus.UNAUTHORIZED);
            }

            return chain.filter(exchange.mutate().request(mutatedRequest).build());
        };
    }

    private Mono<Void> onError(ServerWebExchange exchange, String errMessage, HttpStatus status) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String safeMessage = errMessage == null ? "" : errMessage.replace("\\", "\\\\").replace("\"", "\\\"");
        String json = "{\"error\":\"" + safeMessage + "\",\"status\":" + status.value() + "}";
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        DataBuffer buffer = response.bufferFactory().wrap(bytes);
        return response.writeWith(Mono.just(buffer));
    }
}