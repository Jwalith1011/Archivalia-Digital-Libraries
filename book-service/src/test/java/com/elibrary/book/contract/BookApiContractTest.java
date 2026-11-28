package com.elibrary.book.contract;

import com.elibrary.book.controller.BookController;
import com.elibrary.book.dto.BookRequest;
import com.elibrary.book.dto.BookResponse;
import com.elibrary.book.entity.Book;
import com.elibrary.book.exception.GlobalExceptionHandler;
import com.elibrary.book.repository.BookRepository;
import com.elibrary.book.security.JwtAuthenticationFilter;
import com.elibrary.book.security.JwtUtil;
import com.elibrary.book.security.SecurityConfig;
import com.elibrary.book.service.BookService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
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
import java.util.Date;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Producer API contract tests for /books CRUD endpoints.
 */
@WebMvcTest(controllers = BookController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtUtil.class, BookService.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = {
        "jwt.secret=test-contract-secret-key-must-be-at-least-32-chars!"
})
class BookApiContractTest {

    private static final String SECRET = "test-contract-secret-key-must-be-at-least-32-chars!";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private BookRepository bookRepository;

    private String tokenFor(String role) {
        Key key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        return Jwts.builder()
                .setSubject("tester")
                .claim("userId", 1L)
                .claim("role", role)
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + 3600_000))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }

    @Test
    void bookCrudContracts_matchExpectedJsonSchemasAndStatuses() throws Exception {
        String libToken = tokenFor("ROLE_LIBRARIAN");
        Book saved = new Book("Contract Book", "Author X", "CS", "978-0-111-22222-3", "Press", 3, 3, "A-1");
        saved.setId(42L);

        when(bookRepository.existsByIsbn("978-0-111-22222-3")).thenReturn(false);
        when(bookRepository.save(any(Book.class))).thenReturn(saved);
        when(bookRepository.findAll()).thenReturn(List.of(saved));
        when(bookRepository.findById(42L)).thenReturn(Optional.of(saved));
        when(bookRepository.existsById(42L)).thenReturn(true);

        mockMvc.perform(post("/books")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + libToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Contract Book\",\"author\":\"Author X\",\"category\":\"CS\",\"isbn\":\"978-0-111-22222-3\",\"publisher\":\"Press\",\"totalCopies\":3,\"availableCopies\":3,\"shelfLocation\":\"A-1\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(42))
                .andExpect(jsonPath("$.title").value("Contract Book"))
                .andExpect(jsonPath("$.available").value(true));

        mockMvc.perform(get("/books")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenFor("ROLE_STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(42))
                .andExpect(jsonPath("$[0].isbn").value("978-0-111-22222-3"));

        mockMvc.perform(put("/books/42")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + libToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Contract Book Updated\",\"author\":\"Author X\",\"category\":\"CS\",\"isbn\":\"978-0-111-22222-3\",\"publisher\":\"Press\",\"totalCopies\":4,\"availableCopies\":4,\"shelfLocation\":\"A-2\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(42));

        mockMvc.perform(delete("/books/42")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + libToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Book deleted successfully"));
    }

    @Test
    void validationErrorContract_returns400WithErrorField() throws Exception {
        mockMvc.perform(post("/books")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenFor("ROLE_LIBRARIAN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"\",\"author\":\"\",\"category\":\"\",\"isbn\":\"\",\"totalCopies\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").isString());
    }
}
