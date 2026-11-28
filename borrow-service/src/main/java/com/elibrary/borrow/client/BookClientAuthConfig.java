package com.elibrary.borrow.client;

import com.elibrary.borrow.security.JwtUtil;
import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;

public class BookClientAuthConfig {

    @Bean
    public RequestInterceptor bookServiceAuthInterceptor(JwtUtil jwtUtil) {
        return template -> template.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtUtil.generateServiceToken());
    }
}
