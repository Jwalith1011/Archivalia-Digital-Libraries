package com.elibrary.book.digital;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class DigitalResourceResponse {

    private Long id;
    private String title;
    private String author;
    private String description;
    private String category;
    private String resourceType;
    private LocalDate publicationDate;
    private String fileName;
    private Long fileSizeBytes;
    private String fileUrl;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public DigitalResourceResponse() {
    }

    public static DigitalResourceResponse fromEntity(DigitalResource entity) {
        DigitalResourceResponse res = new DigitalResourceResponse();
        res.setId(entity.getId());
        res.setTitle(entity.getTitle());
        res.setAuthor(entity.getAuthor());
        res.setDescription(entity.getDescription());
        res.setCategory(entity.getCategory());
        res.setResourceType(entity.getResourceType());
        res.setPublicationDate(entity.getPublicationDate());
        res.setFileName(entity.getFileName());
        res.setFileSizeBytes(entity.getFileSizeBytes());
        res.setFileUrl("/digital/resources/" + entity.getId() + "/file");
        res.setCreatedAt(entity.getCreatedAt());
        res.setUpdatedAt(entity.getUpdatedAt());
        return res;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getAuthor() { return author; }
    public void setAuthor(String author) { this.author = author; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getResourceType() { return resourceType; }
    public void setResourceType(String resourceType) { this.resourceType = resourceType; }
    public LocalDate getPublicationDate() { return publicationDate; }
    public void setPublicationDate(LocalDate publicationDate) { this.publicationDate = publicationDate; }
    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }
    public Long getFileSizeBytes() { return fileSizeBytes; }
    public void setFileSizeBytes(Long fileSizeBytes) { this.fileSizeBytes = fileSizeBytes; }
    public String getFileUrl() { return fileUrl; }
    public void setFileUrl(String fileUrl) { this.fileUrl = fileUrl; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
