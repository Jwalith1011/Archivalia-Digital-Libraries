package com.elibrary.book.recommendation;

public class RecommendationItemDTO {
    private String itemType; // BOOK or DIGITAL_RESOURCE
    private Long id;
    private String title;
    private String author;
    private String category;
    private Integer availableCopies;
    private String resourceType;
    private String reason;
    private int score;

    public String getItemType() { return itemType; }
    public void setItemType(String itemType) { this.itemType = itemType; }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getAuthor() { return author; }
    public void setAuthor(String author) { this.author = author; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public Integer getAvailableCopies() { return availableCopies; }
    public void setAvailableCopies(Integer availableCopies) { this.availableCopies = availableCopies; }

    public String getResourceType() { return resourceType; }
    public void setResourceType(String resourceType) { this.resourceType = resourceType; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public int getScore() { return score; }
    public void setScore(int score) { this.score = score; }
}
