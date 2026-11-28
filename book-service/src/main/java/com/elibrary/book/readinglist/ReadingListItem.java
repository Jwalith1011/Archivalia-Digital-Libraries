package com.elibrary.book.readinglist;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "reading_list_items", uniqueConstraints = {
        @UniqueConstraint(name = "uk_reading_list_item", columnNames = {"reading_list_id", "item_type", "item_id"})
})
public class ReadingListItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "reading_list_id", nullable = false)
    private Long readingListId;

    @Column(name = "item_type", nullable = false, length = 30)
    private String itemType; // BOOK or DIGITAL_RESOURCE

    @Column(name = "item_id", nullable = false)
    private Long itemId;

    @Column(name = "item_title", nullable = false, length = 255)
    private String itemTitle;

    @Column(name = "item_author", nullable = false, length = 255)
    private String itemAuthor;

    @Column(length = 100)
    private String category;

    @Column(name = "added_at", nullable = false, updatable = false)
    private LocalDateTime addedAt;

    @PrePersist
    protected void onCreate() {
        if (this.addedAt == null) this.addedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getReadingListId() { return readingListId; }
    public void setReadingListId(Long readingListId) { this.readingListId = readingListId; }

    public String getItemType() { return itemType; }
    public void setItemType(String itemType) { this.itemType = itemType; }

    public Long getItemId() { return itemId; }
    public void setItemId(Long itemId) { this.itemId = itemId; }

    public String getItemTitle() { return itemTitle; }
    public void setItemTitle(String itemTitle) { this.itemTitle = itemTitle; }

    public String getItemAuthor() { return itemAuthor; }
    public void setItemAuthor(String itemAuthor) { this.itemAuthor = itemAuthor; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public LocalDateTime getAddedAt() { return addedAt; }
    public void setAddedAt(LocalDateTime addedAt) { this.addedAt = addedAt; }
}
