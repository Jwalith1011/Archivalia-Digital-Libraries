package com.elibrary.fine.dto;

import com.elibrary.fine.entity.Fine;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public class FineResponse {

    private Long id;
    private Long borrowId;
    private Long userId;
    private int daysOverdue;
    private BigDecimal fineAmount;
    private String fineStatus;
    private LocalDateTime paidDate;
    private LocalDateTime createdAt;
    private String message;

    public FineResponse() {
    }

    public static FineResponse fromEntity(Fine fine, String message) {
        FineResponse res = new FineResponse();
        res.setId(fine.getId());
        res.setBorrowId(fine.getBorrowId());
        res.setUserId(fine.getUserId());
        res.setDaysOverdue(fine.getDaysOverdue());
        res.setFineAmount(fine.getFineAmount());
        res.setFineStatus(fine.getFineStatus());
        res.setPaidDate(fine.getPaidDate());
        res.setCreatedAt(fine.getCreatedAt());
        res.setMessage(message);
        return res;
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
        this.fineAmount = fineAmount;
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

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}