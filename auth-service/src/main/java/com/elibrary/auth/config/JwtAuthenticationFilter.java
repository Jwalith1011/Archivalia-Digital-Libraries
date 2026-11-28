package com.elibrary.auth.config;

import com.elibrary.auth.service.JwtService;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;

    public JwtAuthenticationFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return "/auth/register".equals(path)
                || "/auth/login".equals(path)
                || "/auth/validate".equals(path)
                || path.startsWith("/actuator/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            sendUnauthorized(response, "Missing or invalid Authorization header. A valid JWT Bearer token is required.");
            return;
        }

        String token = authHeader.substring(7).trim();
        if (token.isEmpty() || !jwtService.isTokenValid(token)) {
            SecurityContextHolder.clearContext();
            sendUnauthorized(response, "Unauthorized: Invalid or expired JWT token.");
            return;
        }

        try {
            Claims claims = jwtService.extractClaims(token);
            String username = claims.getSubject() != null ? claims.getSubject().trim() : "";
            Object roleObj = claims.get("role");
            String role = roleObj != null ? String.valueOf(roleObj).trim() : "";
            Object userIdObj = claims.get("userId");
            String userIdStr = userIdObj != null ? String.valueOf(userIdObj).trim() : "";

            if (username.isEmpty() || role.isEmpty() || userIdStr.isEmpty() || Long.parseLong(userIdStr) <= 0) {
                sendUnauthorized(response, "Unauthorized: JWT token is missing required identity claims.");
                return;
            }

            String normalizedRole = role.startsWith("ROLE_") ? role : "ROLE_" + role.toUpperCase();
            UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                    username,
                    null,
                    List.of(new SimpleGrantedAuthority(normalizedRole))
            );
            SecurityContextHolder.getContext().setAuthentication(authentication);
        } catch (Exception ex) {
            SecurityContextHolder.clearContext();
            sendUnauthorized(response, "Unauthorized: Invalid or expired JWT token.");
            return;
        }

        filterChain.doFilter(request, response);
    }

    private void sendUnauthorized(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        String safe = message.replace("\\", "\\\\").replace("\"", "\\\"");
        response.getWriter().write("{\"error\":\"" + safe + "\"}");
    }
}
