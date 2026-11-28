package com.elibrary.fine.controller;

import com.elibrary.fine.dto.FineCalculateRequest;
import com.elibrary.fine.entity.Fine;
import com.elibrary.fine.repository.FineRepository;
import com.elibrary.fine.security.JwtAuthenticationFilter;
import com.elibrary.fine.security.JwtUtil;
import com.elibrary.fine.security.SecurityConfig;
import com.elibrary.fine.service.FineService;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(FineController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtUtil.class, FineService.class})
@TestPropertySource(properties = {
        "jwt.secret=" + FineSecurityTest.TEST_SECRET,
        "fine.rate-per-day=2.00"
})
class FineSecurityTest {

    static final String TEST_SECRET = "TestOnlyFineServiceJwtSecretKeyAtLeast32BytesLong12345";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private FineRepository fineRepository;

    private Fine user10Fine;
    private Fine user20Fine;

    @BeforeEach
    void setUp() {
        user10Fine = new Fine(100L, 10L, 3, 6.00, "UNPAID");
        user10Fine.setId(1L);

        user20Fine = new Fine(200L, 20L, 5, 10.00, "UNPAID");
        user20Fine.setId(2L);

        when(fineRepository.findByBorrowId(100L)).thenReturn(Optional.of(user10Fine));
        when(fineRepository.findByBorrowId(300L)).thenReturn(Optional.empty());
        when(fineRepository.findById(1L)).thenReturn(Optional.of(user10Fine));
        when(fineRepository.findById(2L)).thenReturn(Optional.of(user20Fine));
        when(fineRepository.findByUserIdOrderByCreatedAtDesc(10L)).thenReturn(List.of(user10Fine));
        when(fineRepository.findAll()).thenReturn(List.of(user10Fine, user20Fine));
        when(fineRepository.save(any(Fine.class))).thenAnswer(inv -> {
            Fine f = inv.getArgument(0);
            if (f.getId() == null) f.setId(3L);
            return f;
        });
    }

    private String createToken(Long userId, String username, String role, String tokenType, long expirationOffsetMs) {
        Key key = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        Map<String, Object> claims = new HashMap<>();
        if (userId != null) claims.put("userId", userId);
        if (role != null) claims.put("role", role);
        if (tokenType != null) claims.put("tokenType", tokenType);
        Date now = new Date();
        return Jwts.builder()
                .setClaims(claims)
                .setSubject(username)
                .setIssuedAt(now)
                .setExpiration(new Date(now.getTime() + expirationOffsetMs))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }

    @Test
    void unauthenticatedRequests_evenWithFakeHeaders_returnUnauthorized() throws Exception {
        mockMvc.perform(get("/fines/all")
                        .header("X-User-Role", "ROLE_ADMIN"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/fines/user/10")
                        .header("X-User-Id", "10")
                        .header("X-User-Role", "ROLE_STUDENT"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void invalidExpiredIncompleteJwt_returnsUnauthorized() throws Exception {
        mockMvc.perform(get("/fines/user/10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid.jwt"))
                .andExpect(status().isUnauthorized());

        String expired = createToken(10L, "student10", "ROLE_STUDENT", null, -60_000);
        mockMvc.perform(get("/fines/user/10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + expired))
                .andExpect(status().isUnauthorized());

        String missingUserId = createToken(null, "student10", "ROLE_STUDENT", null, 60_000);
        mockMvc.perform(get("/fines/user/10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + missingUserId))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void ordinaryUsers_cannotCalculateFinesViewAllViewBorrowFineOrAccessOthersFines_evenWithForgedHeaders() throws Exception {
        String studentJwt = createToken(10L, "student10", "ROLE_STUDENT", null, 60_000);
        FineCalculateRequest req = new FineCalculateRequest(300L, 20L, 4);

        mockMvc.perform(post("/fines/calculate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentJwt)
                        .header("X-User-Role", "ROLE_SERVICE")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/fines/all")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentJwt)
                        .header("X-User-Role", "ROLE_SUPER_ADMIN"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/fines/borrow/200")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentJwt)
                        .header("X-User-Role", "ROLE_ADMIN"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/fines/user/20")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentJwt)
                        .header("X-User-Id", "20")
                        .header("X-User-Role", "ROLE_ADMIN"))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/fines/2/pay")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentJwt)
                        .header("X-User-Id", "20")
                        .header("X-User-Role", "ROLE_ADMIN"))
                .andExpect(status().isForbidden());
    }

    @Test
    void studentFacultyResearcher_canViewAndPayOwnFines() throws Exception {
        String studentJwt = createToken(10L, "student10", "ROLE_STUDENT", null, 60_000);

        mockMvc.perform(get("/fines/user/10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].fineAmount").value(6.00))
                .andExpect(jsonPath("$[0].fineStatus").value("UNPAID"));

        mockMvc.perform(put("/fines/1/pay")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fineStatus").value("PAID"))
                .andExpect(jsonPath("$.paidDate").isNotEmpty());
    }

    @Test
    void serviceTokenWithTokenTypeService_canCalculateFineAndReadByBorrowId() throws Exception {
        String serviceJwt = createToken(999999L, "borrow-service", "ROLE_SERVICE", "SERVICE", 60_000);
        FineCalculateRequest req = new FineCalculateRequest(300L, 10L, 4);

        mockMvc.perform(post("/fines/calculate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.daysOverdue").value(4))
                .andExpect(jsonPath("$.fineAmount").value(8.00))
                .andExpect(jsonPath("$.fineStatus").value("UNPAID"));

        mockMvc.perform(get("/fines/borrow/100")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.borrowId").value(100));
    }

    @Test
    void librarianAndSuperAdmin_canAccessAllFinesAndBorrowFines() throws Exception {
        for (String role : List.of("ROLE_LIBRARIAN", "ROLE_SUPER_ADMIN")) {
            String staffJwt = createToken(2L, "staff", role, null, 60_000);

            mockMvc.perform(get("/fines/all")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffJwt))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(2));

            mockMvc.perform(get("/fines/borrow/100")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffJwt))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.userId").value(10));
        }
    }

    @Test
    void calculateFine_invalidInputAndDbConflict_returnStructuredErrorResponses() throws Exception {
        String serviceJwt = createToken(999999L, "borrow-service", "ROLE_SERVICE", "SERVICE", 60_000);

        FineCalculateRequest invalid = new FineCalculateRequest(301L, 10L, 0);
        mockMvc.perform(post("/fines/calculate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").isNotEmpty());

        when(fineRepository.findByBorrowId(302L)).thenReturn(Optional.empty());
        when(fineRepository.save(any(Fine.class))).thenThrow(new DataIntegrityViolationException("Duplicate borrowId"));
        FineCalculateRequest conflict = new FineCalculateRequest(302L, 10L, 2);
        mockMvc.perform(post("/fines/calculate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(conflict)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").isNotEmpty());
    }

    @Test
    void payFine_alreadyPaid_returnsConflict_andCalculationUsesExactDecimalPrecision() throws Exception {
        String studentJwt = createToken(10L, "student10", "ROLE_STUDENT", null, 60_000);

        user10Fine.setFineStatus("PAID");
        mockMvc.perform(put("/fines/1/pay")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentJwt))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").isNotEmpty());

        String serviceJwt = createToken(999999L, "borrow-service", "ROLE_SERVICE", "SERVICE", 60_000);
        when(fineRepository.findByBorrowId(303L)).thenReturn(Optional.empty());
        FineCalculateRequest req = new FineCalculateRequest(303L, 10L, 7);
        mockMvc.perform(post("/fines/calculate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fineAmount").value(14.00));
    }
}
