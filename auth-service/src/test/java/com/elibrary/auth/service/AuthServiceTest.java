package com.elibrary.auth.service;

import com.elibrary.auth.dto.AuthResponse;
import com.elibrary.auth.dto.LoginRequest;
import com.elibrary.auth.dto.RegisterRequest;
import com.elibrary.auth.entity.User;
import com.elibrary.auth.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    private PasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "secret",
                "TestOnlyJwtSecretKeyForUnitTestingPurposesAtLeast32BytesLong12345");
        ReflectionTestUtils.setField(jwtService, "expirationMs", 86400000L);
        authService = new AuthService(userRepository, passwordEncoder, jwtService);
    }

    private void stubSuccessfulRegistration(long assignedId) {
        when(userRepository.existsByUsername(any())).thenReturn(false);
        when(userRepository.existsByEmail(any())).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User u = invocation.getArgument(0);
            u.setId(assignedId);
            return u;
        });
    }

    @Test
    void register_withoutRole_assignsRoleStudentAndHashesPassword() {
        stubSuccessfulRegistration(10L);
        RegisterRequest request = new RegisterRequest("student_one", "student1@univ.edu", "secret123", null, "Student One");

        AuthResponse response = authService.register(request);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();

        assertEquals("ROLE_STUDENT", saved.getRole());
        assertTrue(passwordEncoder.matches("secret123", saved.getPassword()));
        assertNotEquals("secret123", saved.getPassword());

        assertEquals("ROLE_STUDENT", response.getRole());
        assertEquals("ROLE_STUDENT", jwtService.extractRole(response.getToken()));
        assertEquals(10L, jwtService.extractUserId(response.getToken()));
        assertEquals("student_one", jwtService.extractUsername(response.getToken()));
    }

    @Test
    void register_withRoleAdminSupplied_ignoresRoleAndAssignsRoleStudent() {
        stubSuccessfulRegistration(11L);
        RegisterRequest request = new RegisterRequest("attacker1", "attacker1@univ.edu", "secret123", "ROLE_ADMIN", "Attacker One");

        AuthResponse response = authService.register(request);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());

        assertEquals("ROLE_STUDENT", captor.getValue().getRole());
        assertEquals("ROLE_STUDENT", response.getRole());
        assertEquals("ROLE_STUDENT", jwtService.extractRole(response.getToken()));
    }

    @Test
    void register_withRoleSuperAdminSupplied_ignoresRoleAndAssignsRoleStudent() {
        stubSuccessfulRegistration(12L);
        RegisterRequest request = new RegisterRequest("attacker2", "attacker2@univ.edu", "secret123", "ROLE_SUPER_ADMIN", "Attacker Two");

        AuthResponse response = authService.register(request);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());

        assertEquals("ROLE_STUDENT", captor.getValue().getRole());
        assertEquals("ROLE_STUDENT", response.getRole());
        assertEquals("ROLE_STUDENT", jwtService.extractRole(response.getToken()));
    }

    @Test
    void register_withArbitraryRoleSupplied_ignoresRoleAndAssignsRoleStudent() {
        stubSuccessfulRegistration(13L);
        RegisterRequest request = new RegisterRequest("user3", "user3@univ.edu", "secret123", "SUPERUSER_OVERLORD", "User Three");

        AuthResponse response = authService.register(request);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());

        assertEquals("ROLE_STUDENT", captor.getValue().getRole());
        assertEquals("ROLE_STUDENT", response.getRole());
        assertEquals("ROLE_STUDENT", jwtService.extractRole(response.getToken()));
    }

    @Test
    void login_existingAdminAccount_preservesAdminRoleAndIssuesValidJwt() {
        User adminUser = new User(
                "admin",
                "admin@univ.edu",
                passwordEncoder.encode("adminpass123"),
                "ROLE_ADMIN",
                "Library Admin"
        );
        adminUser.setId(2L);

        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(adminUser));

        AuthResponse response = authService.login(new LoginRequest("admin", "adminpass123"));

        assertEquals("ROLE_ADMIN", response.getRole());
        assertEquals(2L, response.getUserId());
        assertEquals("admin", response.getUsername());
        assertTrue(jwtService.isTokenValid(response.getToken()));
        assertEquals("ROLE_ADMIN", jwtService.extractRole(response.getToken()));
    }

    @Test
    void login_invalidPassword_throwsIllegalArgumentException() {
        User user = new User(
                "student1",
                "student1@univ.edu",
                passwordEncoder.encode("correctpass"),
                "ROLE_STUDENT",
                "Student"
        );
        user.setId(1L);

        when(userRepository.findByUsername("student1")).thenReturn(Optional.of(user));

        assertThrows(IllegalArgumentException.class,
                () -> authService.login(new LoginRequest("student1", "wrongpass")));
    }

    @Test
    void register_duplicateNormalizedUsernameOrEmail_throwsIllegalArgumentException() {
        when(userRepository.existsByUsername("student1")).thenReturn(true);
        RegisterRequest dupUser = new RegisterRequest("  student1  ", "new@univ.edu", "secret123", null, "Student");
        assertThrows(IllegalArgumentException.class, () -> authService.register(dupUser));

        when(userRepository.existsByUsername("freshuser")).thenReturn(false);
        when(userRepository.existsByEmail("student1@univ.edu")).thenReturn(true);
        RegisterRequest dupEmail = new RegisterRequest("freshuser", "  STUDENT1@UNIV.EDU  ", "secret123", null, "Student");
        assertThrows(IllegalArgumentException.class, () -> authService.register(dupEmail));
    }
}
