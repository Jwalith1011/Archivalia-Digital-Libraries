package com.elibrary.auth.contract;

import com.elibrary.auth.controller.AuthController;
import com.elibrary.auth.config.JwtAuthenticationFilter;
import com.elibrary.auth.config.SecurityConfig;
import com.elibrary.auth.entity.User;
import com.elibrary.auth.exception.GlobalExceptionHandler;
import com.elibrary.auth.repository.UserRepository;
import com.elibrary.auth.service.AuthService;
import com.elibrary.auth.service.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Producer API contract tests for /auth/register, /auth/login, and /auth/validate.
 */
@WebMvcTest(controllers = AuthController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class, AuthService.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = {
        "jwt.secret=test-auth-contract-secret-at-least-32-chars-long!",
        "jwt.expiration=86400000"
})
class AuthApiContractTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockBean
    private UserRepository userRepository;

    @Test
    void registerLoginAndValidate_returnExpectedJsonContract() throws Exception {
        when(userRepository.existsByUsername("contract_user")).thenReturn(false);
        when(userRepository.existsByEmail("contract@univ.edu")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(88L);
            return u;
        });

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"contract_user\",\"email\":\"contract@univ.edu\",\"password\":\"Pass1234\",\"fullName\":\"Contract User\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isString())
                .andExpect(jsonPath("$.type").value("Bearer"))
                .andExpect(jsonPath("$.userId").value(88))
                .andExpect(jsonPath("$.username").value("contract_user"))
                .andExpect(jsonPath("$.role").value("ROLE_STUDENT"));

        User stored = new User("contract_user", "contract@univ.edu", passwordEncoder.encode("Pass1234"), "ROLE_STUDENT", "Contract User");
        stored.setId(88L);
        when(userRepository.findByUsername("contract_user")).thenReturn(Optional.of(stored));

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"contract_user\",\"password\":\"Pass1234\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isString())
                .andExpect(jsonPath("$.userId").value(88))
                .andExpect(jsonPath("$.role").value("ROLE_STUDENT"));

        mockMvc.perform(get("/auth/validate").param("token", "invalid_token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.valid").value(false));
    }
}
