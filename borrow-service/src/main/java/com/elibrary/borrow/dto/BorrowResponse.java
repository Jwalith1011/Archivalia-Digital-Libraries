package com.elibrary.borrow.dto;

import com.elibrary.borrow.entity.BorrowRecord;
import java.time.LocalDate;

public class BorrowResponse {

    private Long id;
    private Long userId;
    private Long bookId;
    private String bookTitle;
    private LocalDate borrowDate;
    private LocalDate dueDate;
    private LocalDate returnDate;
    private String status;
    private int renewalCount;
    private Double fineAmount;
    private Integer daysOverdue;
    private String message;

    public BorrowResponse() {
    }

    public static BorrowResponse fromEntity(BorrowRecord record, String message) {
        return fromEntity(record, message, null, null);
    }

    public static BorrowResponse fromEntity(BorrowRecord record, String message, Double fineAmount, Integer daysOverdue) {
        BorrowResponse res = new BorrowResponse();
        res.setId(record.getId());
        res.setUserId(record.getUserId());
        res.setBookId(record.getBookId());
        res.setBookTitle(record.getBookTitle());
        res.setBorrowDate(record.getBorrowDate());
        res.setDueDate(record.getDueDate());
        res.setReturnDate(record.getReturnDate());
        res.setStatus(record.getStatus());
        res.setRenewalCount(record.getRenewalCount());
        res.setMessage(message);
        res.setFineAmount(fineAmount);
        res.setDaysOverdue(daysOverdue);
        return res;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Long getBookId() { return bookId; }
    public void setBookId(Long bookId) { this.bookId = bookId; }
    public String getBookTitle() { return bookTitle; }
    public void setBookTitle(String bookTitle) { this.bookTitle = bookTitle; }
    public LocalDate getBorrowDate() { return borrowDate; }
    public void setBorrowDate(LocalDate borrowDate) { this.borrowDate = borrowDate; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public LocalDate getReturnDate() { return returnDate; }
    public void setReturnDate(LocalDate returnDate) { this.returnDate = returnDate; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public int getRenewalCount() { return renewalCount; }
    public void setRenewalCount(int renewalCount) { this.renewalCount = renewalCount; }
    public Double getFineAmount() { return fineAmount; }
    public void setFineAmount(Double fineAmount) { this.fineAmount = fineAmount; }
    public Integer getDaysOverdue() { return daysOverdue; }
    public void setDaysOverdue(Integer daysOverdue) { this.daysOverdue = daysOverdue; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
}