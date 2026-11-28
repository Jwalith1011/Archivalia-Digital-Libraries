package com.elibrary.book.digital;

import com.elibrary.book.security.AuthenticatedUser;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

@RestController
@RequestMapping("/digital")
public class DigitalLibraryController {

    private final DigitalLibraryService digitalLibraryService;

    public DigitalLibraryController(DigitalLibraryService digitalLibraryService) {
        this.digitalLibraryService = digitalLibraryService;
    }

    @GetMapping("/resources")
    public ResponseEntity<?> listResources(
            @RequestParam(value = "query", required = false) String query,
            @RequestParam(value = "category", required = false) String category,
            @RequestParam(value = "resourceType", required = false) String resourceType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        try {
            PageRequest pageable = PageRequest.of(
                    Math.max(0, page),
                    Math.min(Math.max(1, size), 100),
                    Sort.by(Sort.Direction.DESC, "createdAt"));
            Page<DigitalResourceResponse> result = digitalLibraryService.listResources(query, category, resourceType, pageable);
            return ResponseEntity.ok(result);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Collections.singletonMap("error", e.getMessage()));
        }
    }

    @GetMapping("/resources/{id}")
    public ResponseEntity<?> getResource(@PathVariable Long id) {
        try {
            return ResponseEntity.ok(digitalLibraryService.getResourceById(id));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Collections.singletonMap("error", e.getMessage()));
        }
    }

    @GetMapping("/resources/{id}/file")
    public ResponseEntity<?> downloadOrViewPdf(@PathVariable Long id) {
        try {
            DigitalLibraryService.LoadedPdf loaded = digitalLibraryService.loadPdf(id);
            String safeFileName = loaded.fileName().replaceAll("[^a-zA-Z0-9._-]", "_");
            Resource resource = loaded.resource();
            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_PDF)
                    .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + safeFileName + "\"")
                    .body(resource);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Collections.singletonMap("error", e.getMessage()));
        }
    }

    @PostMapping(value = "/resources", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> uploadResource(
            @RequestParam("title") String title,
            @RequestParam("author") String author,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam("category") String category,
            @RequestParam("resourceType") String resourceType,
            @RequestParam(value = "publicationDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate publicationDate,
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal AuthenticatedUser authUser) {
        try {
            Long uploaderId = authUser != null ? authUser.getUserId() : null;
            DigitalResourceResponse created = digitalLibraryService.createResource(
                    title, author, description, category, resourceType, publicationDate, file, uploaderId);
            return ResponseEntity.status(HttpStatus.CREATED).body(created);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Collections.singletonMap("error", e.getMessage()));
        }
    }

    @PutMapping("/resources/{id}")
    public ResponseEntity<?> updateResource(
            @PathVariable Long id,
            @Valid @RequestBody DigitalResourceRequest request) {
        try {
            return ResponseEntity.ok(digitalLibraryService.updateResource(id, request));
        } catch (IllegalArgumentException e) {
            HttpStatus status = e.getMessage() != null && e.getMessage().startsWith("Digital resource not found")
                    ? HttpStatus.NOT_FOUND
                    : HttpStatus.BAD_REQUEST;
            return ResponseEntity.status(status)
                    .body(Collections.singletonMap("error", e.getMessage()));
        }
    }

    @DeleteMapping("/resources/{id}")
    public ResponseEntity<?> deleteResource(@PathVariable Long id) {
        try {
            digitalLibraryService.deleteResource(id);
            return ResponseEntity.ok(Collections.singletonMap("message", "Digital resource deleted successfully"));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Collections.singletonMap("error", e.getMessage()));
        }
    }

    @GetMapping("/bookmarks")
    public ResponseEntity<?> getMyBookmarks(@AuthenticationPrincipal AuthenticatedUser authUser) {
        if (authUser == null || authUser.getUserId() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Collections.singletonMap("error", "Unauthorized: Authenticated user identity is required"));
        }
        List<DigitalResourceResponse> bookmarks = digitalLibraryService.getUserBookmarks(authUser.getUserId());
        return ResponseEntity.ok(bookmarks);
    }

    @PostMapping("/bookmarks/{resourceId}")
    public ResponseEntity<?> addBookmark(
            @PathVariable Long resourceId,
            @AuthenticationPrincipal AuthenticatedUser authUser) {
        if (authUser == null || authUser.getUserId() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Collections.singletonMap("error", "Unauthorized: Authenticated user identity is required"));
        }
        try {
            DigitalResourceResponse saved = digitalLibraryService.addBookmark(authUser.getUserId(), resourceId);
            return ResponseEntity.status(HttpStatus.CREATED).body(saved);
        } catch (DataIntegrityViolationException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Collections.singletonMap("error", "Resource is already bookmarked"));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Collections.singletonMap("error", e.getMessage()));
        }
    }

    @DeleteMapping("/bookmarks/{resourceId}")
    public ResponseEntity<?> removeBookmark(
            @PathVariable Long resourceId,
            @AuthenticationPrincipal AuthenticatedUser authUser) {
        if (authUser == null || authUser.getUserId() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Collections.singletonMap("error", "Unauthorized: Authenticated user identity is required"));
        }
        try {
            digitalLibraryService.removeBookmark(authUser.getUserId(), resourceId);
            return ResponseEntity.ok(Collections.singletonMap("message", "Bookmark removed"));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Collections.singletonMap("error", e.getMessage()));
        }
    }
}
