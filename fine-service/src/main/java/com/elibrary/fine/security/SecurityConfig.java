package com.elibrary.fine.security;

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
                .requestMatchers(HttpMethod.POST, "/fines/calculate").hasAnyRole(
                    "SERVICE", "LIBRARIAN", "SUPER_ADMIN", "ADMIN"
                )
                .requestMatchers(HttpMethod.GET, "/fines/borrow/*").hasAnyRole(
                    "SERVICE", "LIBRARIAN", "SUPER_ADMIN", "ADMIN"
                )
                .requestMatchers(HttpMethod.GET, "/fines/all", "/fines/all/paged").hasAnyRole(
                    "LIBRARIAN", "SUPER_ADMIN", "ADMIN"
                )
                .requestMatchers(HttpMethod.GET, "/fines/user/*").hasAnyRole(
                    "STUDENT", "FACULTY", "RESEARCHER", "LIBRARIAN", "SUPER_ADMIN", "USER", "ADMIN"
                )
                .requestMatchers(HttpMethod.PUT, "/fines/*/pay").hasAnyRole(
                    "STUDENT", "FACULTY", "RESEARCHER", "LIBRARIAN", "SUPER_ADMIN", "USER", "ADMIN"
                )
                .anyRequest().authenticated()
            )
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
