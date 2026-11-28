package com.elibrary.auth.controller;

import com.elibrary.auth.config.JwtAuthenticationFilter;
import com.elibrary.auth.config.SecurityConfig;
import com.elibrary.auth.dto.AdminCreateUserRequest;
import com.elibrary.auth.dto.RoleUpdateRequest;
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
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AdminUserController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, AuthService.class, JwtService.class})
@TestPropertySource(properties = "jwt.secret=TestOnlyAdminControllerJwtSecretAtLeast32BytesLong12345")
class AdminUserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtService jwtService;

    @MockBean
    private UserRepository userRepository;

    private User existingUser;

    @BeforeEach
    void setUp() {
        existingUser = new User("student1", "s1@univ.edu", "hashed", "ROLE_STUDENT", "Student One");
        existingUser.setId(10L);

        when(userRepository.existsByUsername(any())).thenReturn(false);
        when(userRepository.existsByEmail(any())).thenReturn(false);
        when(userRepository.findById(10L)).thenReturn(Optional.of(existingUser));
        when(userRepository.findAll()).thenReturn(List.of(existingUser));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            if (u.getId() == null) u.setId(50L);
            return u;
        });
    }

    @Test
    void unauthenticatedAndNonStaffRoles_cannotAccessAdminUserEndpoints() throws Exception {
        mockMvc.perform(get("/auth/admin/users"))
                .andExpect(status().isUnauthorized());

        for (String role : List.of("ROLE_STUDENT", "ROLE_FACULTY", "ROLE_RESEARCHER")) {
            String token = jwtService.generateToken(10L, "academic", role);

            mockMvc.perform(get("/auth/admin/users")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isForbidden());

            AdminCreateUserRequest createReq = new AdminCreateUserRequest("fac1", "fac1@univ.edu", "password123", "ROLE_FACULTY", "Prof");
            mockMvc.perform(post("/auth/admin/users")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(createReq)))
                    .andExpect(status().isForbidden());

            mockMvc.perform(put("/auth/admin/users/10/role")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new RoleUpdateRequest("ROLE_LIBRARIAN"))))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void librarian_canCreateAcademicUsers_butCannotCreateStaffOrChangeRoles() throws Exception {
        String librarianToken = jwtService.generateToken(5L, "librarian1", "ROLE_LIBRARIAN");

        AdminCreateUserRequest facultyReq = new AdminCreateUserRequest("prof1", "prof1@univ.edu", "password123", "ROLE_FACULTY", "Prof One");
        mockMvc.perform(post("/auth/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + librarianToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(facultyReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("ROLE_FACULTY"));

        AdminCreateUserRequest researcherReq = new AdminCreateUserRequest("res1", "res1@univ.edu", "password123", "ROLE_RESEARCHER", "Researcher One");
        mockMvc.perform(post("/auth/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + librarianToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(researcherReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("ROLE_RESEARCHER"));

        AdminCreateUserRequest staffReq = new AdminCreateUserRequest("lib2", "lib2@univ.edu", "password123", "ROLE_LIBRARIAN", "Lib Two");
        mockMvc.perform(post("/auth/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + librarianToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(staffReq)))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/auth/admin/users/10/role")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + librarianToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RoleUpdateRequest("ROLE_FACULTY"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void superAdminAndLegacyAdmin_canCreateLibrarianAndUpdateRoles_butCannotAssignRoleService() throws Exception {
        for (String adminRole : List.of("ROLE_SUPER_ADMIN", "ROLE_ADMIN")) {
            String adminToken = jwtService.generateToken(2L, "super", adminRole);

            AdminCreateUserRequest libReq = new AdminCreateUserRequest("lib_new", "libnew@univ.edu", "password123", "ROLE_LIBRARIAN", "New Librarian");
            mockMvc.perform(post("/auth/admin/users")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(libReq)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.role").value("ROLE_LIBRARIAN"));

            mockMvc.perform(put("/auth/admin/users/10/role")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new RoleUpdateRequest("ROLE_RESEARCHER"))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.role").value("ROLE_RESEARCHER"));

            mockMvc.perform(put("/auth/admin/users/10/role")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new RoleUpdateRequest("ROLE_SERVICE"))))
                    .andExpect(status().isBadRequest());
        }
    }
}
