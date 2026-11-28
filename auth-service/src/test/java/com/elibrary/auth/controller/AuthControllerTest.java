package com.elibrary.auth.controller;

import com.elibrary.auth.config.JwtAuthenticationFilter;
import com.elibrary.auth.config.SecurityConfig;
import com.elibrary.auth.dto.LoginRequest;
import com.elibrary.auth.dto.RegisterRequest;
import com.elibrary.auth.entity.User;
import com.elibrary.auth.repository.UserRepository;
import com.elibrary.auth.service.AuthService;
import com.elibrary.auth.service.JwtService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, AuthService.class, JwtService.class})
@TestPropertySource(properties = "jwt.secret=TestOnlyAuthControllerJwtSecretAtLeast32BytesLong12345")
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockBean
    private UserRepository userRepository;

    @BeforeEach
    void setUp() {
        when(userRepository.existsByUsername(any())).thenReturn(false);
        when(userRepository.existsByEmail(any())).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User u = invocation.getArgument(0);
            u.setId(100L);
            return u;
        });
    }

    @Test
    void registerEndpoint_noRoleSupplied_returnsCreatedWithRoleStudent() throws Exception {
        RegisterRequest payload = new RegisterRequest("student_a", "studenta@univ.edu", "password123", null, "Student A");

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("ROLE_STUDENT"))
                .andExpect(jsonPath("$.username").value("student_a"))
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void registerEndpoint_roleAdminSupplied_ignoresRoleAndReturnsRoleStudent() throws Exception {
        RegisterRequest payload = new RegisterRequest("attacker_admin", "att1@univ.edu", "password123", "ROLE_ADMIN", "Attacker");

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("ROLE_STUDENT"))
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void registerEndpoint_roleSuperAdminSupplied_ignoresRoleAndReturnsRoleStudent() throws Exception {
        RegisterRequest payload = new RegisterRequest("attacker_super", "att2@univ.edu", "password123", "ROLE_SUPER_ADMIN", "Attacker");

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("ROLE_STUDENT"))
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void loginEndpoint_existingAdminAccount_returnsOkWithAdminRole() throws Exception {
        User admin = new User("admin", "admin@univ.edu", passwordEncoder.encode("adminpassword"), "ROLE_ADMIN", "Admin");
        admin.setId(2L);
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));

        LoginRequest payload = new LoginRequest("admin", "adminpassword");

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ROLE_ADMIN"))
                .andExpect(jsonPath("$.username").value("admin"))
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void registerEndpoint_invalidFields_returnsBadRequestWithErrorField() throws Exception {
        RegisterRequest invalid = new RegisterRequest("ab", "not-an-email", "123", null, "Bad");

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").isNotEmpty());
    }

    @Test
    void registerEndpoint_databaseUniqueConflict_returnsConflictWithErrorField() throws Exception {
        when(userRepository.save(any(User.class))).thenThrow(new DataIntegrityViolationException("Duplicate entry"));

        RegisterRequest payload = new RegisterRequest("dupuser", "dup@univ.edu", "password123", null, "Dup");

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").isNotEmpty());
    }
}
