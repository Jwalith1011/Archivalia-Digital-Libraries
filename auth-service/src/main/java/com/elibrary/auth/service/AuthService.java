package com.elibrary.auth.service;

import com.elibrary.auth.dto.*;
import com.elibrary.auth.entity.AppRole;
import com.elibrary.auth.entity.User;
import com.elibrary.auth.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class AuthService {

    public static final String DEFAULT_PUBLIC_ROLE = AppRole.ROLE_STUDENT.name();

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String normalizedUsername = request.getUsername().trim();
        String normalizedEmail = request.getEmail().trim().toLowerCase();

        if (userRepository.existsByUsername(normalizedUsername)) {
            throw new IllegalArgumentException("Username '" + normalizedUsername + "' is already taken");
        }

        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new IllegalArgumentException("Email '" + normalizedEmail + "' is already registered");
        }

        // Public registration always assigns ROLE_STUDENT; any client-supplied role is ignored
        // to prevent privilege escalation.
        String assignedRole = DEFAULT_PUBLIC_ROLE;

        User user = new User(
                normalizedUsername,
                normalizedEmail,
                passwordEncoder.encode(request.getPassword()),
                assignedRole,
                request.getFullName() != null ? request.getFullName().trim() : normalizedUsername
        );

        User savedUser = userRepository.save(user);
        String token = jwtService.generateToken(savedUser.getId(), savedUser.getUsername(), savedUser.getRole());

        return new AuthResponse(
                token,
                savedUser.getId(),
                savedUser.getUsername(),
                savedUser.getEmail(),
                savedUser.getRole(),
                "Registration successful"
        );
    }

    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByUsername(request.getUsername())
                .orElseThrow(() -> new IllegalArgumentException("Invalid username or password"));

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new IllegalArgumentException("Invalid username or password");
        }

        String token = jwtService.generateToken(user.getId(), user.getUsername(), user.getRole());

        return new AuthResponse(
                token,
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getRole(),
                "Login successful"
        );
    }

    public ValidateResponse validateToken(String token) {
        if (token != null && token.startsWith("Bearer ")) {
            token = token.substring(7);
        }

        if (!jwtService.isTokenValid(token)) {
            return new ValidateResponse(false, null, null, null, "Invalid or expired JWT token");
        }

        String username = jwtService.extractUsername(token);
        Long userId = jwtService.extractUserId(token);
        String role = jwtService.extractRole(token);

        return new ValidateResponse(true, userId, username, role, "Token is valid");
    }

    @Transactional
    public UserSummaryResponse createUserByAdmin(AdminCreateUserRequest request, boolean callerIsSuperAdmin) {
        String normalizedUsername = request.getUsername().trim();
        String normalizedEmail = request.getEmail().trim().toLowerCase();

        if (userRepository.existsByUsername(normalizedUsername)) {
            throw new IllegalArgumentException("Username '" + normalizedUsername + "' is already taken");
        }
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new IllegalArgumentException("Email '" + normalizedEmail + "' is already registered");
        }

        AppRole targetRole = AppRole.fromString(request.getRole())
                .orElseThrow(() -> new IllegalArgumentException("Unsupported role: " + request.getRole() + ". Allowed roles: ROLE_STUDENT, ROLE_FACULTY, ROLE_RESEARCHER, ROLE_LIBRARIAN, ROLE_SUPER_ADMIN"));

        if (targetRole.isStaffRole() && !callerIsSuperAdmin) {
            throw new AccessDeniedException("Only Super Admin can provision Librarian or Super Admin accounts");
        }

        User user = new User(
                normalizedUsername,
                normalizedEmail,
                passwordEncoder.encode(request.getPassword()),
                targetRole.name(),
                request.getFullName() != null ? request.getFullName().trim() : normalizedUsername
        );

        return UserSummaryResponse.fromEntity(userRepository.save(user));
    }

    @Transactional
    public UserSummaryResponse updateUserRole(Long userId, String requestedRole, boolean callerIsSuperAdmin) {
        if (!callerIsSuperAdmin) {
            throw new AccessDeniedException("Only Super Admin can assign or change user roles");
        }

        AppRole targetRole = AppRole.fromString(requestedRole)
                .orElseThrow(() -> new IllegalArgumentException("Unsupported role: " + requestedRole + ". Allowed roles: ROLE_STUDENT, ROLE_FACULTY, ROLE_RESEARCHER, ROLE_LIBRARIAN, ROLE_SUPER_ADMIN"));

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found with id: " + userId));

        user.setRole(targetRole.name());
        return UserSummaryResponse.fromEntity(userRepository.save(user));
    }

    public List<UserSummaryResponse> listAllUsers() {
        return userRepository.findAll()
                .stream()
                .map(UserSummaryResponse::fromEntity)
                .collect(Collectors.toList());
    }

    public Page<UserSummaryResponse> listUsersPaged(Pageable pageable) {
        return userRepository.findAll(pageable)
                .map(UserSummaryResponse::fromEntity);
    }
}