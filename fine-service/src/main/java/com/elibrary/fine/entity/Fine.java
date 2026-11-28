package com.elibrary.fine.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

@Entity
@Table(name = "fines")
public class Fine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "borrow_id", nullable = false, unique = true)
    private Long borrowId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "days_overdue", nullable = false)
    private int daysOverdue;

    @Column(name = "fine_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal fineAmount;

    @Column(name = "fine_status", nullable = false, length = 20)
    private String fineStatus; // UNPAID, PAID

    @Column(name = "paid_date")
    private LocalDateTime paidDate;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    public Fine() {
    }

    public Fine(Long borrowId, Long userId, int daysOverdue, BigDecimal fineAmount, String fineStatus) {
        this.borrowId = borrowId;
        this.userId = userId;
        this.daysOverdue = daysOverdue;
        this.fineAmount = fineAmount != null ? fineAmount.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        this.fineStatus = fineStatus;
        this.createdAt = LocalDateTime.now();
    }

    public Fine(Long borrowId, Long userId, int daysOverdue, double fineAmount, String fineStatus) {
        this(borrowId, userId, daysOverdue, BigDecimal.valueOf(fineAmount).setScale(2, RoundingMode.HALF_UP), fineStatus);
    }

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getBorrowId() {
        return borrowId;
    }

    public void setBorrowId(Long borrowId) {
        this.borrowId = borrowId;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public int getDaysOverdue() {
        return daysOverdue;
    }

    public void setDaysOverdue(int daysOverdue) {
        this.daysOverdue = daysOverdue;
    }

    public BigDecimal getFineAmount() {
        return fineAmount;
    }

    public void setFineAmount(BigDecimal fineAmount) {
        this.fineAmount = fineAmount != null ? fineAmount.setScale(2, RoundingMode.HALF_UP) : null;
    }

    public String getFineStatus() {
        return fineStatus;
    }

    public void setFineStatus(String fineStatus) {
        this.fineStatus = fineStatus;
    }

    public LocalDateTime getPaidDate() {
        return paidDate;
    }

    public void setPaidDate(LocalDateTime paidDate) {
        this.paidDate = paidDate;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}