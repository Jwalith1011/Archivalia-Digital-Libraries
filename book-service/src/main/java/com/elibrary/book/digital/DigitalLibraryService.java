package com.elibrary.book.digital;

import org.springframework.core.io.Resource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class DigitalLibraryService {

    private final DigitalResourceRepository resourceRepository;
    private final DigitalBookmarkRepository bookmarkRepository;
    private final DigitalStorageService storageService;

    public DigitalLibraryService(DigitalResourceRepository resourceRepository,
                                 DigitalBookmarkRepository bookmarkRepository,
                                 DigitalStorageService storageService) {
        this.resourceRepository = resourceRepository;
        this.bookmarkRepository = bookmarkRepository;
        this.storageService = storageService;
    }

    @Transactional
    public DigitalResourceResponse createResource(String title,
                                                  String author,
                                                  String description,
                                                  String category,
                                                  String resourceType,
                                                  LocalDate publicationDate,
                                                  MultipartFile file,
                                                  Long uploadedByUserId) {
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Title is required");
        }
        if (author == null || author.isBlank()) {
            throw new IllegalArgumentException("Author is required");
        }
        if (category == null || category.isBlank()) {
            throw new IllegalArgumentException("Category is required");
        }

        ResourceType validatedType = ResourceType.fromString(resourceType)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Invalid resourceType. Allowed values: RESEARCH_PAPER, EBOOK, JOURNAL, PDF_DOCUMENT"));

        String storedKey = storageService.storePdf(file);
        String displayFileName = file.getOriginalFilename() != null ? file.getOriginalFilename().trim() : "document.pdf";

        DigitalResource resource = new DigitalResource();
        resource.setTitle(title.trim());
        resource.setAuthor(author.trim());
        resource.setDescription(description != null ? description.trim() : null);
        resource.setCategory(category.trim());
        resource.setResourceType(validatedType.name());
        resource.setPublicationDate(publicationDate);
        resource.setFileName(displayFileName);
        resource.setFileLocation(storedKey);
        resource.setFileSizeBytes(file.getSize());
        resource.setUploadedByUserId(uploadedByUserId);

        try {
            return DigitalResourceResponse.fromEntity(resourceRepository.save(resource));
        } catch (RuntimeException ex) {
            storageService.deletePdfIfExists(storedKey);
            throw ex;
        }
    }

    public Page<DigitalResourceResponse> listResources(String query, String category, String resourceType, Pageable pageable) {
        String normalizedType = null;
        if (resourceType != null && !resourceType.isBlank()) {
            normalizedType = ResourceType.fromString(resourceType)
                    .orElseThrow(() -> new IllegalArgumentException("Invalid resourceType filter"))
                    .name();
        }
        return resourceRepository.searchAndFilter(
                        query != null ? query.trim() : null,
                        category != null ? category.trim() : null,
                        normalizedType,
                        pageable)
                .map(DigitalResourceResponse::fromEntity);
    }

    public DigitalResourceResponse getResourceById(Long id) {
        DigitalResource resource = resourceRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Digital resource not found with id: " + id));
        return DigitalResourceResponse.fromEntity(resource);
    }

    @Transactional
    public DigitalResourceResponse updateResource(Long id, DigitalResourceRequest request) {
        DigitalResource resource = resourceRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Digital resource not found with id: " + id));

        ResourceType validatedType = ResourceType.fromString(request.getResourceType())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Invalid resourceType. Allowed values: RESEARCH_PAPER, EBOOK, JOURNAL, PDF_DOCUMENT"));

        resource.setTitle(request.getTitle().trim());
        resource.setAuthor(request.getAuthor().trim());
        resource.setDescription(request.getDescription() != null ? request.getDescription().trim() : null);
        resource.setCategory(request.getCategory().trim());
        resource.setResourceType(validatedType.name());
        resource.setPublicationDate(request.getPublicationDate());

        return DigitalResourceResponse.fromEntity(resourceRepository.save(resource));
    }

    @Transactional
    public void deleteResource(Long id) {
        DigitalResource resource = resourceRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Digital resource not found with id: " + id));
        String storedKey = resource.getFileLocation();
        bookmarkRepository.deleteByResourceId(id);
        resourceRepository.delete(resource);
        storageService.deletePdfIfExists(storedKey);
    }

    public LoadedPdf loadPdf(Long id) {
        DigitalResource resource = resourceRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Digital resource not found with id: " + id));
        Resource fileResource = storageService.loadPdfAsResource(resource.getFileLocation());
        return new LoadedPdf(resource.getFileName(), fileResource);
    }

    @Transactional
    public DigitalResourceResponse addBookmark(Long userId, Long resourceId) {
        DigitalResource resource = resourceRepository.findById(resourceId)
                .orElseThrow(() -> new IllegalArgumentException("Digital resource not found with id: " + resourceId));

        if (bookmarkRepository.existsByUserIdAndResourceId(userId, resourceId)) {
            throw new DataIntegrityViolationException("Resource is already bookmarked");
        }

        bookmarkRepository.save(new DigitalBookmark(userId, resource));
        return DigitalResourceResponse.fromEntity(resource);
    }

    @Transactional
    public void removeBookmark(Long userId, Long resourceId) {
        DigitalBookmark bookmark = bookmarkRepository.findByUserIdAndResourceId(userId, resourceId)
                .orElseThrow(() -> new IllegalArgumentException("Bookmark not found for this user and resource"));
        bookmarkRepository.delete(bookmark);
    }

    public List<DigitalResourceResponse> getUserBookmarks(Long userId) {
        return bookmarkRepository.findByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(b -> DigitalResourceResponse.fromEntity(b.getResource()))
                .collect(Collectors.toList());
    }

    public record LoadedPdf(String fileName, Resource resource) {
    }
}
