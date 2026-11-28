package com.elibrary.borrow.dto;

public class FineCalculateRequest {
    private Long borrowId;
    private Long userId;
    private Integer daysOverdue;

    public FineCalculateRequest() {
    }

    public FineCalculateRequest(Long borrowId, Long userId, Integer daysOverdue) {
        this.borrowId = borrowId;
        this.userId = userId;
        this.daysOverdue = daysOverdue;
    }

    public Long getBorrowId() { return borrowId; }
    public void setBorrowId(Long borrowId) { this.borrowId = borrowId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Integer getDaysOverdue() { return daysOverdue; }
    public void setDaysOverdue(Integer daysOverdue) { this.daysOverdue = daysOverdue; }
}