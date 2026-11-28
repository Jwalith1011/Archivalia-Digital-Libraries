package com.elibrary.book.recommendation;

import com.elibrary.book.digital.DigitalBookmark;
import com.elibrary.book.digital.DigitalBookmarkRepository;
import com.elibrary.book.digital.DigitalResource;
import com.elibrary.book.digital.DigitalResourceRepository;
import com.elibrary.book.entity.Book;
import com.elibrary.book.readinglist.ReadingListItem;
import com.elibrary.book.readinglist.ReadingListItemRepository;
import com.elibrary.book.repository.BookRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.*;

@Service
public class RecommendationService {

    private final BookRepository bookRepository;
    private final DigitalResourceRepository digitalResourceRepository;
    private final DigitalBookmarkRepository digitalBookmarkRepository;
    private final ReadingListItemRepository readingListItemRepository;
    private RestTemplate restTemplate;

    public RecommendationService(BookRepository bookRepository,
                                 DigitalResourceRepository digitalResourceRepository,
                                 DigitalBookmarkRepository digitalBookmarkRepository,
                                 ReadingListItemRepository readingListItemRepository) {
        this.bookRepository = bookRepository;
        this.digitalResourceRepository = digitalResourceRepository;
        this.digitalBookmarkRepository = digitalBookmarkRepository;
        this.readingListItemRepository = readingListItemRepository;
    }

    @Autowired(required = false)
    public void setRestTemplate(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    public Map<String, Object> getRecommendationsForUser(Long userId, String authHeader) {
        Map<String, Integer> categoryScores = new HashMap<>();
        Map<String, String> categorySource = new HashMap<>();
        Set<Long> excludedBookIds = new HashSet<>();
        Set<Long> excludedDigitalIds = new HashSet<>();

        // 1. Borrowing activity from BORROW-SERVICE (best-effort; degrades gracefully)
        if (restTemplate != null && authHeader != null && !authHeader.isBlank()) {
            try {
                HttpHeaders headers = new HttpHeaders();
                headers.set(HttpHeaders.AUTHORIZATION, authHeader);
                ResponseEntity<List<Map<String, Object>>> resp = restTemplate.exchange(
                        "http://BORROW-SERVICE/borrow/user/" + userId,
                        HttpMethod.GET,
                        new HttpEntity<>(headers),
                        new ParameterizedTypeReference<>() {}
                );
                List<Map<String, Object>> loans = resp.getBody();
                if (loans != null) {
                    for (Map<String, Object> loan : loans) {
                        Object bookIdObj = loan.get("bookId");
                        if (bookIdObj != null) {
                            Long bookId = Long.valueOf(bookIdObj.toString());
                            excludedBookIds.add(bookId);
                            bookRepository.findById(bookId).ifPresent(book ->
                                    addCategorySignal(categoryScores, categorySource, book.getCategory(), 3, "borrowing activity"));
                        }
                    }
                }
            } catch (Exception ignored) {
                // Borrow service unavailable; continue with local bookmarks & reading lists
            }
        }

        // 2. Bookmarked digital resources
        List<DigitalBookmark> bookmarks = digitalBookmarkRepository.findByUserIdOrderByCreatedAtDesc(userId);
        for (DigitalBookmark bm : bookmarks) {
            if (bm.getResource() != null) {
                excludedDigitalIds.add(bm.getResource().getId());
                addCategorySignal(categoryScores, categorySource, bm.getResource().getCategory(), 2, "bookmarked resources");
            }
        }

        // 3. Reading list items
        List<ReadingListItem> listItems = readingListItemRepository.findAllByUserId(userId);
        for (ReadingListItem item : listItems) {
            if ("BOOK".equalsIgnoreCase(item.getItemType())) {
                excludedBookIds.add(item.getItemId());
            } else if ("DIGITAL_RESOURCE".equalsIgnoreCase(item.getItemType())) {
                excludedDigitalIds.add(item.getItemId());
            }
            addCategorySignal(categoryScores, categorySource, item.getCategory(), 1, "reading lists");
        }

        if (categoryScores.isEmpty()) {
            return Map.of(
                    "topCategories", List.of(),
                    "basisSummary", "Borrow books, bookmark digital resources, or curate reading lists to receive personalized recommendations.",
                    "recommendations", List.of()
            );
        }

        List<RecommendationItemDTO> bookRecs = new ArrayList<>();
        for (Book book : bookRepository.findAll()) {
            if (excludedBookIds.contains(book.getId()) || book.getCategory() == null) {
                continue;
            }
            String normCat = book.getCategory().trim().toLowerCase(Locale.ROOT);
            Integer score = categoryScores.get(normCat);
            if (score != null && score > 0) {
                RecommendationItemDTO dto = new RecommendationItemDTO();
                dto.setItemType("BOOK");
                dto.setId(book.getId());
                dto.setTitle(book.getTitle());
                dto.setAuthor(book.getAuthor());
                dto.setCategory(book.getCategory());
                dto.setAvailableCopies(book.getAvailableCopies());
                dto.setScore(score + (book.getAvailableCopies() > 0 ? 1 : 0));
                dto.setReason("Matches your " + categorySource.getOrDefault(normCat, "library activity") + " in " + book.getCategory());
                bookRecs.add(dto);
            }
        }
        bookRecs.sort(Comparator.comparingInt(RecommendationItemDTO::getScore).reversed());

        List<RecommendationItemDTO> digitalRecs = new ArrayList<>();
        for (DigitalResource res : digitalResourceRepository.findAll()) {
            if (excludedDigitalIds.contains(res.getId()) || res.getCategory() == null) {
                continue;
            }
            String normCat = res.getCategory().trim().toLowerCase(Locale.ROOT);
            Integer score = categoryScores.get(normCat);
            if (score != null && score > 0) {
                RecommendationItemDTO dto = new RecommendationItemDTO();
                dto.setItemType("DIGITAL_RESOURCE");
                dto.setId(res.getId());
                dto.setTitle(res.getTitle());
                dto.setAuthor(res.getAuthor());
                dto.setCategory(res.getCategory());
                dto.setResourceType(res.getResourceType());
                dto.setScore(score);
                dto.setReason("Matches your " + categorySource.getOrDefault(normCat, "library activity") + " in " + res.getCategory());
                digitalRecs.add(dto);
            }
        }
        digitalRecs.sort(Comparator.comparingInt(RecommendationItemDTO::getScore).reversed());

        List<RecommendationItemDTO> combined = new ArrayList<>();
        combined.addAll(bookRecs.stream().limit(5).toList());
        combined.addAll(digitalRecs.stream().limit(5).toList());
        combined.sort(Comparator.comparingInt(RecommendationItemDTO::getScore).reversed());

        List<String> topCategories = categoryScores.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(3)
                .map(Map.Entry::getKey)
                .toList();

        return Map.of(
                "topCategories", topCategories,
                "basisSummary", "Personalized from your borrowing activity, bookmarks, and reading lists.",
                "recommendations", combined
        );
    }

    private void addCategorySignal(Map<String, Integer> scores,
                                   Map<String, String> sources,
                                   String category,
                                   int weight,
                                   String sourceLabel) {
        if (category == null || category.isBlank()) {
            return;
        }
        String norm = category.trim().toLowerCase(Locale.ROOT);
        scores.merge(norm, weight, Integer::sum);
        sources.putIfAbsent(norm, sourceLabel);
    }
}
