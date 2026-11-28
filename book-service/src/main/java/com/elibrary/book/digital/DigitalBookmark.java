package com.elibrary.book.digital;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(
    name = "digital_bookmarks",
    uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "resource_id"})
)
public class DigitalBookmark {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "resource_id", nullable = false)
    private DigitalResource resource;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    public DigitalBookmark() {
    }

    public DigitalBookmark(Long userId, DigitalResource resource) {
        this.userId = userId;
        this.resource = resource;
        this.createdAt = LocalDateTime.now();
    }

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public DigitalResource getResource() { return resource; }
    public void setResource(DigitalResource resource) { this.resource = resource; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
