package com.elibrary.borrow.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((request, response, authException) -> {
                    response.setStatus(HttpStatus.UNAUTHORIZED.value());
                    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    response.getWriter().write("{\"error\":\"Unauthorized: Authentication is required.\"}");
                })
                .accessDeniedHandler((request, response, accessDeniedException) -> {
                    response.setStatus(HttpStatus.FORBIDDEN.value());
                    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    response.getWriter().write("{\"error\":\"Access denied: Insufficient permissions for this operation.\"}");
                })
            )
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.GET, "/borrow/active", "/borrow/active/paged", "/borrow/reservations").hasAnyRole("LIBRARIAN", "SUPER_ADMIN", "ADMIN")
                .requestMatchers(HttpMethod.POST, "/borrow/reservations/*/notify").hasAnyRole("LIBRARIAN", "SUPER_ADMIN", "ADMIN")
                .requestMatchers(HttpMethod.GET, "/borrow/user/*", "/borrow/reservations/my", "/borrow/notifications").hasAnyRole(
                    "STUDENT", "FACULTY", "RESEARCHER", "LIBRARIAN", "SUPER_ADMIN", "USER", "ADMIN"
                )
                .requestMatchers(HttpMethod.POST, "/borrow/checkout", "/borrow/return/*", "/borrow/renew/*", "/borrow/reservations", "/borrow/reservations/*/cancel").hasAnyRole(
                    "STUDENT", "FACULTY", "RESEARCHER", "LIBRARIAN", "SUPER_ADMIN", "USER", "ADMIN"
                )
                .requestMatchers(HttpMethod.PUT, "/borrow/notifications/*/read", "/borrow/notifications/read-all").hasAnyRole(
                    "STUDENT", "FACULTY", "RESEARCHER", "LIBRARIAN", "SUPER_ADMIN", "USER", "ADMIN"
                )
                .anyRequest().authenticated()
            )
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
