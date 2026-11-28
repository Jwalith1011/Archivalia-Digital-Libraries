package com.elibrary.book.controller;

import com.elibrary.book.dto.BookRequest;
import com.elibrary.book.entity.Book;
import com.elibrary.book.repository.BookRepository;
import com.elibrary.book.security.JwtAuthenticationFilter;
import com.elibrary.book.security.JwtUtil;
import com.elibrary.book.security.SecurityConfig;
import com.elibrary.book.service.BookService;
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

@WebMvcTest(BookController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtUtil.class, BookService.class})
@TestPropertySource(properties = "jwt.secret=" + BookSecurityTest.TEST_SECRET)
class BookSecurityTest {

    static final String TEST_SECRET = "TestOnlyBookServiceJwtSecretKeyAtLeast32BytesLong12345";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private BookRepository bookRepository;

    private Book sampleBook;

    @BeforeEach
    void setUp() {
        sampleBook = new Book("Effective Java", "Joshua Bloch", "Programming", "978-0134685991", "Addison-Wesley", 5, 3, "CS-101");
        sampleBook.setId(1L);

        when(bookRepository.findAll()).thenReturn(List.of(sampleBook));
        when(bookRepository.findById(1L)).thenReturn(Optional.of(sampleBook));
        when(bookRepository.existsById(1L)).thenReturn(true);
        when(bookRepository.existsByIsbn(any())).thenReturn(false);
        when(bookRepository.findByTitleContainingIgnoreCaseOrAuthorContainingIgnoreCaseOrCategoryContainingIgnoreCase(any(), any(), any()))
                .thenReturn(List.of(sampleBook));
        when(bookRepository.save(any(Book.class))).thenAnswer(inv -> {
            Book b = inv.getArgument(0);
            if (b.getId() == null) b.setId(2L);
            return b;
        });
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
    void directRequest_noJwtEvenWithFakeAdminHeaders_returnsUnauthorized() throws Exception {
        mockMvc.perform(get("/books")
                        .header("X-User-Id", "1")
                        .header("X-User-Role", "ROLE_ADMIN"))
                .andExpect(status().isUnauthorized());

        BookRequest req = new BookRequest("Clean Code", "Robert Martin", "CS", "978-0132350884", "Prentice Hall", 3, 3, "CS-102");
        mockMvc.perform(post("/books")
                        .header("X-User-Id", "1")
                        .header("X-User-Role", "ROLE_SUPER_ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void directRequest_invalidOrExpiredOrIncompleteJwt_returnsUnauthorized() throws Exception {
        mockMvc.perform(get("/books")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid.jwt.token"))
                .andExpect(status().isUnauthorized());

        String expired = createToken(10L, "student1", "ROLE_STUDENT", -60_000);
        mockMvc.perform(get("/books")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + expired))
                .andExpect(status().isUnauthorized());

        String missingRole = createToken(10L, "student1", null, 60_000);
        mockMvc.perform(get("/books")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + missingRole))
                .andExpect(status().isUnauthorized());

        String missingUserId = createToken(null, "student1", "ROLE_STUDENT", 60_000);
        mockMvc.perform(get("/books")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + missingUserId))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void studentJwtWithFakeAdminHeader_cannotCreateOrDeleteOrModifyStock() throws Exception {
        String studentJwt = createToken(10L, "student1", "ROLE_STUDENT", 60_000);
        BookRequest req = new BookRequest("Clean Code", "Robert Martin", "CS", "978-0132350884", "Prentice Hall", 3, 3, "CS-102");

        mockMvc.perform(post("/books")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentJwt)
                        .header("X-User-Role", "ROLE_ADMIN")
                        .header("X-User-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/books/1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentJwt)
                        .header("X-User-Role", "ROLE_LIBRARIAN"))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/books/1/reduce-stock")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentJwt)
                        .header("X-User-Role", "ROLE_SERVICE"))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/books/1/restore-stock")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentJwt))
                .andExpect(status().isForbidden());
    }

    @Test
    void studentFacultyResearcher_canReadAndSearchBooks() throws Exception {
        for (String role : List.of("ROLE_STUDENT", "ROLE_FACULTY", "ROLE_RESEARCHER")) {
            String jwt = createToken(20L, "academic_user", role, 60_000);

            mockMvc.perform(get("/books")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].title").value("Effective Java"));

            mockMvc.perform(get("/books/1")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.isbn").value("978-0134685991"));

            mockMvc.perform(get("/books/search").param("query", "Java")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].author").value("Joshua Bloch"));
        }
    }

    @Test
    void facultyAndResearcher_cannotCreateOrDeleteBooks() throws Exception {
        BookRequest req = new BookRequest("Clean Code", "Robert Martin", "CS", "978-0132350884", "Prentice Hall", 3, 3, "CS-102");
        for (String role : List.of("ROLE_FACULTY", "ROLE_RESEARCHER")) {
            String jwt = createToken(21L, "user", role, 60_000);

            mockMvc.perform(post("/books")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(req)))
                    .andExpect(status().isForbidden());

            mockMvc.perform(delete("/books/1")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void librarianAndSuperAdmin_canCreateAndDeleteBooks() throws Exception {
        BookRequest req = new BookRequest("Clean Code", "Robert Martin", "CS", "978-0132350884", "Prentice Hall", 3, 3, "CS-102");
        for (String role : List.of("ROLE_LIBRARIAN", "ROLE_SUPER_ADMIN")) {
            String jwt = createToken(2L, "staff", role, 60_000);

            mockMvc.perform(post("/books")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(req)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.title").value("Clean Code"));

            mockMvc.perform(delete("/books/1")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void trustedServiceRole_canReduceAndRestoreStock() throws Exception {
        String serviceJwt = createToken(999L, "borrow-service", "ROLE_SERVICE", 60_000);

        Book reduced = new Book("Effective Java", "Joshua Bloch", "Programming", "978-0134685991", "Addison-Wesley", 5, 2, "CS-101");
        reduced.setId(1L);
        Book restored = new Book("Effective Java", "Joshua Bloch", "Programming", "978-0134685991", "Addison-Wesley", 5, 3, "CS-101");
        restored.setId(1L);

        when(bookRepository.decrementAvailableCopiesIfAvailable(1L)).thenReturn(1);
        when(bookRepository.incrementAvailableCopiesIfBelowTotal(1L)).thenReturn(1);
        when(bookRepository.findById(1L)).thenReturn(Optional.of(reduced), Optional.of(restored));

        mockMvc.perform(put("/books/1/reduce-stock")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableCopies").value(2));

        mockMvc.perform(put("/books/1/restore-stock")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableCopies").value(3));
    }

    @Test
    void addBook_invalidFieldsAndDuplicateNormalizedIsbnAndDbConflict_returnStructuredError() throws Exception {
        String staffJwt = createToken(2L, "librarian", "ROLE_LIBRARIAN", 60_000);

        BookRequest invalid = new BookRequest("", "Author", "CS", "123", "Press", 0, 0, "A-1");
        mockMvc.perform(post("/books")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").isNotEmpty());

        when(bookRepository.existsByIsbn("978-0134685991")).thenReturn(true);
        BookRequest dupIsbn = new BookRequest("Effective Java", "Joshua Bloch", "CS", "  978-0134685991  ", "Press", 3, 3, "A-1");
        mockMvc.perform(post("/books")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dupIsbn)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("A book with ISBN '978-0134685991' already exists"));

        when(bookRepository.existsByIsbn("978-9999999999")).thenReturn(false);
        when(bookRepository.save(any(Book.class))).thenThrow(new DataIntegrityViolationException("Duplicate ISBN"));
        BookRequest dbConflict = new BookRequest("New Book", "Author", "CS", "978-9999999999", "Press", 2, 2, "A-2");
        mockMvc.perform(post("/books")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dbConflict)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").isNotEmpty());
    }

    @Test
    void updateBook_enforcesStaffRoles_validatesStockAgainstBorrowedCopies_andReturns404WhenMissing() throws Exception {
        String studentJwt = createToken(10L, "student1", "ROLE_STUDENT", 60_000);
        String librarianJwt = createToken(2L, "librarian", "ROLE_LIBRARIAN", 60_000);

        // sampleBook has totalCopies=5, availableCopies=3 => 2 copies are currently borrowed
        BookRequest validUpdate = new BookRequest("Effective Java 3rd Ed", "Joshua Bloch", "Programming", "978-0134685991", "Addison-Wesley", 6, 4, "CS-101");

        // Student cannot update
        mockMvc.perform(put("/books/1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validUpdate)))
                .andExpect(status().isForbidden());

        // Missing book returns 404
        when(bookRepository.findById(999L)).thenReturn(Optional.empty());
        mockMvc.perform(put("/books/999")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + librarianJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validUpdate)))
                .andExpect(status().isNotFound());

        // Cannot set availableCopies higher than totalCopies - borrowedCopies (5 - 2 = 3, or 6 - 2 = 4)
        BookRequest restoreBorrowedAttempt = new BookRequest("Effective Java", "Joshua Bloch", "Programming", "978-0134685991", "Addison-Wesley", 5, 5, "CS-101");
        mockMvc.perform(put("/books/1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + librarianJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(restoreBorrowedAttempt)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").isNotEmpty());

        // Negative availableCopies rejected by @Valid
        BookRequest negativeAvailable = new BookRequest("Effective Java", "Joshua Bloch", "Programming", "978-0134685991", "Addison-Wesley", 5, -1, "CS-101");
        mockMvc.perform(put("/books/1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + librarianJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(negativeAvailable)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").isNotEmpty());

        // Valid update succeeds
        mockMvc.perform(put("/books/1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + librarianJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validUpdate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Effective Java 3rd Ed"))
                .andExpect(jsonPath("$.availableCopies").value(4));
    }
}
