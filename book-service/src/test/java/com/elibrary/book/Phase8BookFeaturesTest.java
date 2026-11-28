package com.elibrary.book;

import com.elibrary.book.digital.DigitalBookmark;
import com.elibrary.book.digital.DigitalBookmarkRepository;
import com.elibrary.book.digital.DigitalResource;
import com.elibrary.book.digital.DigitalResourceRepository;
import com.elibrary.book.entity.Book;
import com.elibrary.book.readinglist.*;
import com.elibrary.book.recommendation.RecommendationController;
import com.elibrary.book.recommendation.RecommendationService;
import com.elibrary.book.repository.BookRepository;
import com.elibrary.book.security.JwtAuthenticationFilter;
import com.elibrary.book.security.JwtUtil;
import com.elibrary.book.security.SecurityConfig;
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

@WebMvcTest(controllers = {ReadingListController.class, RecommendationController.class})
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtUtil.class, ReadingListService.class, RecommendationService.class})
@TestPropertySource(properties = {
        "jwt.secret=test-phase8-secret-key-must-be-at-least-32-chars!"
})
class Phase8BookFeaturesTest {

    private static final String SECRET = "test-phase8-secret-key-must-be-at-least-32-chars!";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ReadingListRepository readingListRepository;

    @MockBean
    private ReadingListItemRepository readingListItemRepository;

    @MockBean
    private BookRepository bookRepository;

    @MockBean
    private DigitalResourceRepository digitalResourceRepository;

    @MockBean
    private DigitalBookmarkRepository digitalBookmarkRepository;

    private String generateToken(Long userId, String username, String role) {
        Key key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        return Jwts.builder()
                .setSubject(username)
                .claim("userId", userId)
                .claim("role", role)
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + 3600_000))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }

    @Test
    void readingList_createAndPreventCrossUserAccess() throws Exception {
        String user10Token = generateToken(10L, "student10", "ROLE_STUDENT");
        String user20Token = generateToken(20L, "student20", "ROLE_STUDENT");

        when(readingListRepository.existsByUserIdAndNameIgnoreCase(10L, "Thesis Sources")).thenReturn(false);
        when(readingListRepository.save(any(ReadingList.class))).thenAnswer(inv -> {
            ReadingList list = inv.getArgument(0);
            list.setId(1L);
            return list;
        });

        mockMvc.perform(post("/reading-lists")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user10Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Thesis Sources\",\"description\":\"Core references\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Thesis Sources"));

        ReadingList ownedBy10 = new ReadingList();
        ownedBy10.setId(1L);
        ownedBy10.setUserId(10L);
        ownedBy10.setName("Thesis Sources");
        when(readingListRepository.findById(1L)).thenReturn(Optional.of(ownedBy10));

        mockMvc.perform(put("/reading-lists/1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user20Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Hijacked\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void readingList_addDuplicateItemReturnsConflict() throws Exception {
        String token = generateToken(10L, "student10", "ROLE_STUDENT");

        ReadingList list = new ReadingList();
        list.setId(1L);
        list.setUserId(10L);
        list.setName("ML Papers");
        when(readingListRepository.findById(1L)).thenReturn(Optional.of(list));
        when(readingListItemRepository.existsByReadingListIdAndItemTypeAndItemId(1L, "BOOK", 5L)).thenReturn(true);

        mockMvc.perform(post("/reading-lists/1/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"itemType\":\"BOOK\",\"itemId\":5}"))
                .andExpect(status().isConflict());
    }

    @Test
    void recommendations_emptyWhenNoActivity_andExplainableWhenBookmarksExist() throws Exception {
        String token = generateToken(10L, "student10", "ROLE_STUDENT");

        when(digitalBookmarkRepository.findByUserIdOrderByCreatedAtDesc(10L)).thenReturn(List.of());
        when(readingListItemRepository.findAllByUserId(10L)).thenReturn(List.of());

        mockMvc.perform(get("/recommendations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recommendations").isEmpty());

        DigitalResource bookmarkedRes = new DigitalResource();
        bookmarkedRes.setId(100L);
        bookmarkedRes.setTitle("Bookmarked AI Paper");
        bookmarkedRes.setAuthor("Author A");
        bookmarkedRes.setCategory("Artificial Intelligence");
        bookmarkedRes.setResourceType("RESEARCH_PAPER");

        DigitalBookmark bm = new DigitalBookmark();
        bm.setId(1L);
        bm.setUserId(10L);
        bm.setResource(bookmarkedRes);

        DigitalResource candidateRes = new DigitalResource();
        candidateRes.setId(101L);
        candidateRes.setTitle("Recommended AI Paper");
        candidateRes.setAuthor("Author B");
        candidateRes.setCategory("Artificial Intelligence");
        candidateRes.setResourceType("RESEARCH_PAPER");

        Book candidateBook = new Book("Deep Learning", "Goodfellow", "Artificial Intelligence", "9780262035613", "MIT", 3, 2, "AI-1");
        candidateBook.setId(200L);

        when(digitalBookmarkRepository.findByUserIdOrderByCreatedAtDesc(10L)).thenReturn(List.of(bm));
        when(digitalResourceRepository.findAll()).thenReturn(List.of(bookmarkedRes, candidateRes));
        when(bookRepository.findAll()).thenReturn(List.of(candidateBook));

        mockMvc.perform(get("/recommendations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recommendations.length()").value(2))
                .andExpect(jsonPath("$.recommendations[0].reason").exists());
    }
}
