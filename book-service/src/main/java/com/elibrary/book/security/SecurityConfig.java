package com.elibrary.book.security;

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
                .requestMatchers(HttpMethod.GET, "/books", "/books/*", "/books/search").hasAnyRole(
                    "STUDENT", "FACULTY", "RESEARCHER", "LIBRARIAN", "SUPER_ADMIN", "USER", "ADMIN", "SERVICE"
                )
                .requestMatchers(HttpMethod.POST, "/books").hasAnyRole("LIBRARIAN", "SUPER_ADMIN", "ADMIN")
                .requestMatchers(HttpMethod.PUT, "/books/*/reduce-stock", "/books/*/restore-stock").hasAnyRole(
                    "SERVICE", "LIBRARIAN", "SUPER_ADMIN", "ADMIN"
                )
                .requestMatchers(HttpMethod.PUT, "/books/*").hasAnyRole("LIBRARIAN", "SUPER_ADMIN", "ADMIN")
                .requestMatchers(HttpMethod.DELETE, "/books/*").hasAnyRole("LIBRARIAN", "SUPER_ADMIN", "ADMIN")
                .requestMatchers(HttpMethod.GET, "/digital/resources", "/digital/resources/*", "/digital/resources/*/file").hasAnyRole(
                    "STUDENT", "FACULTY", "RESEARCHER", "LIBRARIAN", "SUPER_ADMIN", "USER", "ADMIN"
                )
                .requestMatchers(HttpMethod.POST, "/digital/resources").hasAnyRole("LIBRARIAN", "SUPER_ADMIN", "ADMIN")
                .requestMatchers(HttpMethod.PUT, "/digital/resources/*").hasAnyRole("LIBRARIAN", "SUPER_ADMIN", "ADMIN")
                .requestMatchers(HttpMethod.DELETE, "/digital/resources/*").hasAnyRole("LIBRARIAN", "SUPER_ADMIN", "ADMIN")
                .requestMatchers("/digital/bookmarks", "/digital/bookmarks/*").hasAnyRole(
                    "STUDENT", "FACULTY", "RESEARCHER", "LIBRARIAN", "SUPER_ADMIN", "USER", "ADMIN"
                )
                .requestMatchers("/reading-lists", "/reading-lists/**", "/recommendations").hasAnyRole(
                    "STUDENT", "FACULTY", "RESEARCHER", "LIBRARIAN", "SUPER_ADMIN", "USER", "ADMIN"
                )
                .anyRequest().authenticated()
            )
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
