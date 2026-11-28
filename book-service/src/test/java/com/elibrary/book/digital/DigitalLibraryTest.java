package com.elibrary.book.digital;

import com.elibrary.book.exception.GlobalExceptionHandler;
import com.elibrary.book.security.JwtAuthenticationFilter;
import com.elibrary.book.security.JwtUtil;
import com.elibrary.book.security.SecurityConfig;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.Key;
import java.time.LocalDate;
import java.util.*;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(DigitalLibraryController.class)
@Import({
    SecurityConfig.class,
    JwtAuthenticationFilter.class,
    JwtUtil.class,
    GlobalExceptionHandler.class,
    DigitalLibraryService.class,
    DigitalStorageService.class
})
@TestPropertySource(properties = "jwt.secret=" + DigitalLibraryTest.TEST_SECRET)
class DigitalLibraryTest {

    static final String TEST_SECRET = "TestOnlyDigitalLibraryJwtSecretKeyAtLeast32Bytes12345";

    @TempDir
    static Path tempStorageDir;

    @DynamicPropertySource
    static void registerStorageDir(DynamicPropertyRegistry registry) {
        registry.add("digital.storage-dir", () -> tempStorageDir.toAbsolutePath().toString());
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private DigitalStorageService storageService;

    @MockBean
    private DigitalResourceRepository resourceRepository;

    @MockBean
    private DigitalBookmarkRepository bookmarkRepository;

    private DigitalResource savedResource;

    @BeforeEach
    void setUp() {
        byte[] pdfBytes = "%PDF-1.4\n1 0 obj\n<< /Type /Catalog >>\nendobj\n%%EOF".getBytes(StandardCharsets.US_ASCII);
        MockMultipartFile validPdf = new MockMultipartFile("file", "paper.pdf", "application/pdf", pdfBytes);
        String storedKey = storageService.storePdf(validPdf);

        savedResource = new DigitalResource();
        savedResource.setId(1L);
        savedResource.setTitle("Distributed Systems Paper");
        savedResource.setAuthor("Leslie Lamport");
        savedResource.setDescription("Foundational paper on logical clocks");
        savedResource.setCategory("Computer Science");
        savedResource.setResourceType("RESEARCH_PAPER");
        savedResource.setPublicationDate(LocalDate.of(1978, 7, 1));
        savedResource.setFileName("paper.pdf");
        savedResource.setFileLocation(storedKey);
        savedResource.setFileSizeBytes((long) pdfBytes.length);

        when(resourceRepository.findById(1L)).thenReturn(Optional.of(savedResource));
        when(resourceRepository.searchAndFilter(any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(savedResource)));
        when(resourceRepository.save(any(DigitalResource.class))).thenAnswer(inv -> {
            DigitalResource r = inv.getArgument(0);
            if (r.getId() == null) r.setId(2L);
            return r;
        });
    }

    private String createToken(Long userId, String username, String role) {
        Key key = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", userId);
        claims.put("role", role);
        Date now = new Date();
        return Jwts.builder()
                .setClaims(claims)
                .setSubject(username)
                .setIssuedAt(now)
                .setExpiration(new Date(now.getTime() + 60_000))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }

    @Test
    void uploadPdf_requiresLibrarianOrSuperAdmin_validatesPdfMagicBytes_andHidesServerPath() throws Exception {
        byte[] validPdfBytes = "%PDF-1.7\n%TestPDF\n".getBytes(StandardCharsets.US_ASCII);
        MockMultipartFile validPdf = new MockMultipartFile("file", "ebook.pdf", "application/pdf", validPdfBytes);

        String studentJwt = createToken(10L, "student1", "ROLE_STUDENT");
        mockMvc.perform(multipart("/digital/resources")
                        .file(validPdf)
                        .param("title", "AI Handbook")
                        .param("author", "Russell")
                        .param("category", "AI")
                        .param("resourceType", "EBOOK")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentJwt))
                .andExpect(status().isForbidden());

        String librarianJwt = createToken(2L, "librarian", "ROLE_LIBRARIAN");
        mockMvc.perform(multipart("/digital/resources")
                        .file(validPdf)
                        .param("title", "AI Handbook")
                        .param("author", "Russell")
                        .param("category", "AI")
                        .param("resourceType", "EBOOK")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + librarianJwt))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("AI Handbook"))
                .andExpect(jsonPath("$.fileUrl").value("/digital/resources/2/file"))
                .andExpect(content().string(not(containsString("fileLocation"))))
                .andExpect(content().string(not(containsString(tempStorageDir.toString()))));

        MockMultipartFile fakePdf = new MockMultipartFile("file", "malware.pdf", "application/pdf", "NOT_A_PDF".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/digital/resources")
                        .file(fakePdf)
                        .param("title", "Fake")
                        .param("author", "X")
                        .param("category", "AI")
                        .param("resourceType", "PDF_DOCUMENT")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + librarianJwt))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").isNotEmpty());
    }

    @Test
    void pdfAccess_andSearchFilter_workForAuthorizedUsers_andRejectUnauthenticated() throws Exception {
        mockMvc.perform(get("/digital/resources/1/file"))
                .andExpect(status().isUnauthorized());

        String researcherJwt = createToken(30L, "researcher1", "ROLE_RESEARCHER");
        mockMvc.perform(get("/digital/resources/1/file")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + researcherJwt))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(content().string(containsString("%PDF-1.4")));

        mockMvc.perform(get("/digital/resources")
                        .param("query", "Lamport")
                        .param("category", "Computer Science")
                        .param("resourceType", "RESEARCH_PAPER")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + researcherJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Distributed Systems Paper"));
    }

    @Test
    void updateAndDeleteResource_enforcesStaffRoles() throws Exception {
        String facultyJwt = createToken(20L, "faculty1", "ROLE_FACULTY");
        DigitalResourceRequest req = new DigitalResourceRequest();
        req.setTitle("Updated Paper");
        req.setAuthor("Lamport");
        req.setCategory("Distributed Systems");
        req.setResourceType("JOURNAL");

        mockMvc.perform(put("/digital/resources/1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + facultyJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());

        String superAdminJwt = createToken(1L, "super", "ROLE_SUPER_ADMIN");
        mockMvc.perform(put("/digital/resources/1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + superAdminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated Paper"))
                .andExpect(jsonPath("$.resourceType").value("JOURNAL"));

        mockMvc.perform(delete("/digital/resources/1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + superAdminJwt))
                .andExpect(status().isOk());
    }

    @Test
    void bookmarks_preventDuplicates_andEnforceUserOwnership() throws Exception {
        String studentJwt = createToken(10L, "student1", "ROLE_STUDENT");

        when(bookmarkRepository.existsByUserIdAndResourceId(10L, 1L)).thenReturn(false);
        mockMvc.perform(post("/digital/bookmarks/1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentJwt))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1));

        when(bookmarkRepository.existsByUserIdAndResourceId(10L, 1L)).thenReturn(true);
        mockMvc.perform(post("/digital/bookmarks/1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentJwt))
                .andExpect(status().isConflict());

        DigitalBookmark bm = new DigitalBookmark(10L, savedResource);
        when(bookmarkRepository.findByUserIdOrderByCreatedAtDesc(10L)).thenReturn(List.of(bm));
        mockMvc.perform(get("/digital/bookmarks")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Distributed Systems Paper"));

        // Different user (userId=99) cannot remove user 10's bookmark
        String otherUserJwt = createToken(99L, "other", "ROLE_FACULTY");
        when(bookmarkRepository.findByUserIdAndResourceId(99L, 1L)).thenReturn(Optional.empty());
        mockMvc.perform(delete("/digital/bookmarks/1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherUserJwt))
                .andExpect(status().isNotFound());

        when(bookmarkRepository.findByUserIdAndResourceId(eq(10L), eq(1L))).thenReturn(Optional.of(bm));
        mockMvc.perform(delete("/digital/bookmarks/1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentJwt))
                .andExpect(status().isOk());
    }
}
