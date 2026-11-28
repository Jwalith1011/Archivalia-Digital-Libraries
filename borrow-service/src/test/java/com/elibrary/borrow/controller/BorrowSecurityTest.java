package com.elibrary.borrow.controller;

import com.elibrary.borrow.client.BookClient;
import com.elibrary.borrow.client.FineClient;
import com.elibrary.borrow.dto.BookDTO;
import com.elibrary.borrow.dto.CheckoutRequest;
import com.elibrary.borrow.dto.FineCalculateRequest;
import com.elibrary.borrow.dto.FineDTO;
import com.elibrary.borrow.entity.BorrowRecord;
import com.elibrary.borrow.repository.BorrowRepository;
import com.elibrary.borrow.security.JwtAuthenticationFilter;
import com.elibrary.borrow.security.JwtUtil;
import com.elibrary.borrow.security.SecurityConfig;
import com.elibrary.borrow.service.BorrowPolicy;
import com.elibrary.borrow.service.BorrowService;
import com.fasterxml.jackson.databind.ObjectMapper;
import feign.FeignException;
import feign.Request;
import feign.RequestTemplate;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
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

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.time.LocalDate;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(BorrowController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtUtil.class, BorrowPolicy.class, BorrowService.class})
@TestPropertySource(properties = "jwt.secret=" + BorrowSecurityTest.TEST_SECRET)
class BorrowSecurityTest {

    static final String TEST_SECRET = "TestOnlyBorrowServiceJwtSecretKeyAtLeast32BytesLong1234";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private BorrowRepository borrowRepository;

    @MockBean
    private BookClient bookClient;

    @MockBean
    private FineClient fineClient;

    private BorrowRecord user10Record;
    private BorrowRecord user20Record;

    @BeforeEach
    void setUp() {
        user10Record = new BorrowRecord(10L, 1L, "Effective Java", LocalDate.now().minusDays(2), LocalDate.now().plusDays(12), "BORROWED");
        user10Record.setId(100L);

        user20Record = new BorrowRecord(20L, 1L, "Effective Java", LocalDate.now().minusDays(3), LocalDate.now().plusDays(11), "BORROWED");
        user20Record.setId(200L);

        BookDTO book = new BookDTO();
        book.setId(1L);
        book.setTitle("Effective Java");
        book.setAuthor("Joshua Bloch");
        book.setIsbn("978-0134685991");
        book.setTotalCopies(5);
        book.setAvailableCopies(3);

        BookDTO reducedBook = new BookDTO();
        reducedBook.setId(1L);
        reducedBook.setTitle("Effective Java");
        reducedBook.setAuthor("Joshua Bloch");
        reducedBook.setIsbn("978-0134685991");
        reducedBook.setTotalCopies(5);
        reducedBook.setAvailableCopies(2);

        when(bookClient.getBookById(1L)).thenReturn(book);
        when(bookClient.reduceStock(1L)).thenReturn(reducedBook);
        when(bookClient.restoreStock(1L)).thenReturn(book);

        when(borrowRepository.findById(100L)).thenReturn(Optional.of(user10Record));
        when(borrowRepository.findById(200L)).thenReturn(Optional.of(user20Record));
        when(borrowRepository.findByUserIdOrderByBorrowDateDesc(10L)).thenReturn(List.of(user10Record));
        when(borrowRepository.findByStatusIn(List.of("BORROWED", "OVERDUE"))).thenReturn(List.of(user10Record, user20Record));
        when(borrowRepository.save(any(BorrowRecord.class))).thenAnswer(inv -> {
            BorrowRecord r = inv.getArgument(0);
            if (r.getId() == null) r.setId(101L);
            return r;
        });
        when(fineClient.calculateFine(any(FineCalculateRequest.class))).thenReturn(new FineDTO());
    }

    private String createToken(Long userId, String username, String role, long expirationOffsetMs) {
        Key key = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        Map<String, Object> claims = new HashMap<>();
        if (userId != null) claims.put("userId", userId);
        if (role != null) claims.put("role", role);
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
    void directUnauthenticatedAccess_withFakeIdentityHeaders_returnsUnauthorized() throws Exception {
        mockMvc.perform(get("/borrow/user/10")
                        .header("X-User-Id", "10")
                        .header("X-User-Role", "ROLE_ADMIN"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/borrow/active")
                        .header("X-User-Role", "ROLE_SUPER_ADMIN"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void invalidExpiredIncompleteJwt_returnsUnauthorized() throws Exception {
        mockMvc.perform(get("/borrow/user/10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid.token"))
                .andExpect(status().isUnauthorized());

        String expired = createToken(10L, "student10", "ROLE_STUDENT", -60_000);
        mockMvc.perform(get("/borrow/user/10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + expired))
                .andExpect(status().isUnauthorized());

        String missingUserId = createToken(null, "student10", "ROLE_STUDENT", 60_000);
        mockMvc.perform(get("/borrow/user/10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + missingUserId))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void student_cannotViewOtherUserHistoryOrActiveBorrowingsOrReturnOthersBook_evenWithForgedHeaders() throws Exception {
        String studentJwt = createToken(10L, "student10", "ROLE_STUDENT", 60_000);

        mockMvc.perform(get("/borrow/user/20")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentJwt)
                        .header("X-User-Id", "20")
                        .header("X-User-Role", "ROLE_ADMIN"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/borrow/active")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentJwt)
                        .header("X-User-Role", "ROLE_LIBRARIAN"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/borrow/return/200")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentJwt)
                        .header("X-User-Id", "20")
                        .header("X-User-Role", "ROLE_ADMIN"))
                .andExpect(status().isForbidden());
    }

    @Test
    void student_checkoutAndReturnOwnBook_usesVerifiedJwtUserIdAndCallsBookClient() throws Exception {
        String studentJwt = createToken(10L, "student10", "ROLE_STUDENT", 60_000);

        // Even if client tries to pass userId=20 in body or header, JWT userId=10 is enforced
        CheckoutRequest req = new CheckoutRequest(1L, 20L);
        mockMvc.perform(post("/borrow/checkout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentJwt)
                        .header("X-User-Id", "20")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(10))
                .andExpect(jsonPath("$.status").value("BORROWED"));

        verify(bookClient).getBookById(1L);
        verify(bookClient).reduceStock(1L);

        mockMvc.perform(get("/borrow/user/10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(100));

        mockMvc.perform(post("/borrow/return/100")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RETURNED"));

        verify(bookClient).restoreStock(1L);
    }

    @Test
    void librarianAndSuperAdmin_canAccessActiveBorrowingsAndOtherUserHistory() throws Exception {
        for (String role : List.of("ROLE_LIBRARIAN", "ROLE_SUPER_ADMIN")) {
            String staffJwt = createToken(2L, "staff", role, 60_000);

            mockMvc.perform(get("/borrow/active")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffJwt))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(2));

            mockMvc.perform(get("/borrow/user/10")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffJwt))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].userId").value(10));
        }
    }

    @Test
    void checkout_invalidBody_andFeignNotFoundVsServiceUnavailable_returnAccurateStatuses() throws Exception {
        String studentJwt = createToken(10L, "student10", "ROLE_STUDENT", 60_000);

        mockMvc.perform(post("/borrow/checkout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").isNotEmpty());

        Request dummyReq = Request.create(Request.HttpMethod.GET, "/books/404", Map.of(), null, new RequestTemplate());
        when(bookClient.getBookById(404L)).thenThrow(new FeignException.NotFound("Not found", dummyReq, null, null));

        mockMvc.perform(post("/borrow/checkout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CheckoutRequest(404L, null))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Book not found with ID: 404"));

        when(bookClient.getBookById(503L)).thenThrow(new FeignException.ServiceUnavailable("Down", dummyReq, null, null));

        mockMvc.perform(post("/borrow/checkout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CheckoutRequest(503L, null))))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error").isNotEmpty());
    }
}
