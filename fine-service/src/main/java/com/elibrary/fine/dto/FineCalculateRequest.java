package com.elibrary.fine.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public class FineCalculateRequest {

    @NotNull(message = "borrowId is required")
    private Long borrowId;

    @NotNull(message = "userId is required")
    private Long userId;

    @NotNull(message = "daysOverdue is required")
    @Min(value = 1, message = "daysOverdue must be at least 1")
    private Integer daysOverdue;

    public FineCalculateRequest() {
    }

    public FineCalculateRequest(Long borrowId, Long userId, Integer daysOverdue) {
        this.borrowId = borrowId;
        this.userId = userId;
        this.daysOverdue = daysOverdue;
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

    public Integer getDaysOverdue() {
        return daysOverdue;
    }

    public void setDaysOverdue(Integer daysOverdue) {
        this.daysOverdue = daysOverdue;
    }
}