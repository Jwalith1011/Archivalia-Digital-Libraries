package com.elibrary.book.readinglist;

import com.elibrary.book.digital.DigitalResource;
import com.elibrary.book.digital.DigitalResourceRepository;
import com.elibrary.book.entity.Book;
import com.elibrary.book.repository.BookRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class ReadingListService {

    private final ReadingListRepository readingListRepository;
    private final ReadingListItemRepository readingListItemRepository;
    private final BookRepository bookRepository;
    private final DigitalResourceRepository digitalResourceRepository;

    public ReadingListService(ReadingListRepository readingListRepository,
                              ReadingListItemRepository readingListItemRepository,
                              BookRepository bookRepository,
                              DigitalResourceRepository digitalResourceRepository) {
        this.readingListRepository = readingListRepository;
        this.readingListItemRepository = readingListItemRepository;
        this.bookRepository = bookRepository;
        this.digitalResourceRepository = digitalResourceRepository;
    }

    public List<Map<String, Object>> getUserLists(Long userId) {
        return readingListRepository.findByUserIdOrderByUpdatedAtDesc(userId).stream()
                .map(list -> toResponse(list, readingListItemRepository.findByReadingListIdOrderByAddedAtDesc(list.getId())))
                .toList();
    }

    @Transactional
    public Map<String, Object> createList(Long userId, String name, String description) {
        String normalizedName = normalizeName(name);
        if (readingListRepository.existsByUserIdAndNameIgnoreCase(userId, normalizedName)) {
            throw new DuplicateEntryException("You already have a reading list named '" + normalizedName + "'");
        }
        ReadingList list = new ReadingList();
        list.setUserId(userId);
        list.setName(normalizedName);
        list.setDescription(description != null && !description.isBlank() ? description.trim() : null);
        ReadingList saved = readingListRepository.save(list);
        return toResponse(saved, List.of());
    }

    @Transactional
    public Map<String, Object> renameList(Long listId, Long userId, String name, String description) {
        ReadingList list = getOwnedList(listId, userId);
        String normalizedName = normalizeName(name);
        if (readingListRepository.existsByUserIdAndNameIgnoreCaseAndIdNot(userId, normalizedName, listId)) {
            throw new DuplicateEntryException("You already have a reading list named '" + normalizedName + "'");
        }
        list.setName(normalizedName);
        if (description != null) {
            list.setDescription(description.isBlank() ? null : description.trim());
        }
        ReadingList saved = readingListRepository.save(list);
        return toResponse(saved, readingListItemRepository.findByReadingListIdOrderByAddedAtDesc(listId));
    }

    @Transactional
    public void deleteList(Long listId, Long userId) {
        ReadingList list = getOwnedList(listId, userId);
        readingListItemRepository.deleteByReadingListId(listId);
        readingListRepository.delete(list);
    }

    @Transactional
    public ReadingListItem addItem(Long listId, Long userId, String itemType, Long itemId) {
        ReadingList list = getOwnedList(listId, userId);
        if (itemType == null || itemId == null) {
            throw new IllegalArgumentException("itemType and itemId are required");
        }
        String normalizedType = itemType.trim().toUpperCase();
        if (!"BOOK".equals(normalizedType) && !"DIGITAL_RESOURCE".equals(normalizedType)) {
            throw new IllegalArgumentException("itemType must be BOOK or DIGITAL_RESOURCE");
        }

        if (readingListItemRepository.existsByReadingListIdAndItemTypeAndItemId(listId, normalizedType, itemId)) {
            throw new DuplicateEntryException("This resource is already in reading list '" + list.getName() + "'");
        }

        ReadingListItem item = new ReadingListItem();
        item.setReadingListId(listId);
        item.setItemType(normalizedType);
        item.setItemId(itemId);

        if ("BOOK".equals(normalizedType)) {
            Book book = bookRepository.findById(itemId)
                    .orElseThrow(() -> new ResourceNotFoundException("Book not found with ID: " + itemId));
            item.setItemTitle(book.getTitle());
            item.setItemAuthor(book.getAuthor());
            item.setCategory(book.getCategory());
        } else {
            DigitalResource res = digitalResourceRepository.findById(itemId)
                    .orElseThrow(() -> new ResourceNotFoundException("Digital resource not found with ID: " + itemId));
            item.setItemTitle(res.getTitle());
            item.setItemAuthor(res.getAuthor());
            item.setCategory(res.getCategory());
        }

        return readingListItemRepository.save(item);
    }

    @Transactional
    public void removeItem(Long listId, Long itemEntryId, Long userId) {
        getOwnedList(listId, userId);
        ReadingListItem item = readingListItemRepository.findById(itemEntryId)
                .orElseThrow(() -> new ResourceNotFoundException("Reading list item not found with ID: " + itemEntryId));
        if (!item.getReadingListId().equals(listId)) {
            throw new AccessDeniedException("Access denied: Item does not belong to the specified reading list");
        }
        readingListItemRepository.delete(item);
    }

    private ReadingList getOwnedList(Long listId, Long userId) {
        ReadingList list = readingListRepository.findById(listId)
                .orElseThrow(() -> new ResourceNotFoundException("Reading list not found with ID: " + listId));
        if (!list.getUserId().equals(userId)) {
            throw new AccessDeniedException("Access denied: You can only manage your own private reading lists");
        }
        return list;
    }

    private String normalizeName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Reading list name is required");
        }
        String trimmed = name.trim();
        if (trimmed.length() > 120) {
            throw new IllegalArgumentException("Reading list name must not exceed 120 characters");
        }
        return trimmed;
    }

    private Map<String, Object> toResponse(ReadingList list, List<ReadingListItem> items) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", list.getId());
        map.put("userId", list.getUserId());
        map.put("name", list.getName());
        map.put("description", list.getDescription());
        map.put("createdAt", list.getCreatedAt());
        map.put("updatedAt", list.getUpdatedAt());
        map.put("items", items);
        return map;
    }

    public static class DuplicateEntryException extends RuntimeException {
        public DuplicateEntryException(String message) { super(message); }
    }

    public static class ResourceNotFoundException extends RuntimeException {
        public ResourceNotFoundException(String message) { super(message); }
    }
}
