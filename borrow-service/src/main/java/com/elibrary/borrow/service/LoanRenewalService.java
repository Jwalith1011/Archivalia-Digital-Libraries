package com.elibrary.borrow.service;

import com.elibrary.borrow.dto.BorrowResponse;
import com.elibrary.borrow.entity.BorrowRecord;
import com.elibrary.borrow.repository.BookReservationRepository;
import com.elibrary.borrow.repository.BorrowRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Service
public class LoanRenewalService {

    private final BorrowRepository borrowRepository;
    private final BookReservationRepository reservationRepository;
    private final BorrowPolicy borrowPolicy;
    private final NotificationService notificationService;

    public LoanRenewalService(BorrowRepository borrowRepository,
                              BookReservationRepository reservationRepository,
                              BorrowPolicy borrowPolicy,
                              NotificationService notificationService) {
        this.borrowRepository = borrowRepository;
        this.reservationRepository = reservationRepository;
        this.borrowPolicy = borrowPolicy;
        this.notificationService = notificationService;
    }

    @Transactional
    public BorrowResponse renewLoan(Long borrowId, Long authenticatedUserId, boolean isPrivilegedStaff) {
        BorrowRecord record = borrowRepository.findById(borrowId)
                .orElseThrow(() -> new IllegalArgumentException("Borrow record not found with ID: " + borrowId));

        if (!isPrivilegedStaff && (authenticatedUserId == null || !authenticatedUserId.equals(record.getUserId()))) {
            throw new AccessDeniedException("Access denied: You can only renew your own loans");
        }

        if ("RETURNED".equalsIgnoreCase(record.getStatus())) {
            throw new IllegalStateException("Cannot renew a loan that has already been returned.");
        }

        LocalDate today = LocalDate.now();
        boolean isOverdue = "OVERDUE".equalsIgnoreCase(record.getStatus()) || record.getDueDate().isBefore(today);
        if (isOverdue && !borrowPolicy.isAllowOverdueRenewal()) {
            throw new IllegalStateException("Overdue loans cannot be renewed under current library policy. Please return the book.");
        }

        if (record.getRenewalCount() >= borrowPolicy.getMaxRenewals()) {
            throw new IllegalStateException("Renewal limit reached (" + record.getRenewalCount() + "/" + borrowPolicy.getMaxRenewals() + ").");
        }

        if (reservationRepository.existsByBookIdAndUserIdNotAndStatusIn(
                record.getBookId(), record.getUserId(), ReservationService.ACTIVE_RESERVATION_STATUSES)) {
            throw new RenewalConflictException("Cannot renew: another user has an active reservation for this book.");
        }

        LocalDate newDueDate = record.getDueDate().plusDays(borrowPolicy.getRenewalDays());
        record.setDueDate(newDueDate);
        record.setRenewalCount(record.getRenewalCount() + 1);
        if ("OVERDUE".equalsIgnoreCase(record.getStatus()) && !newDueDate.isBefore(today)) {
            record.setStatus("BORROWED");
        }

        BorrowRecord saved = borrowRepository.save(record);

        notificationService.createNotification(
                saved.getUserId(),
                "LOAN_RENEWED",
                "Loan Renewed",
                "Your loan for '" + saved.getBookTitle() + "' has been renewed. New due date: " + newDueDate + ".",
                saved.getId()
        );

        return BorrowResponse.fromEntity(saved, "Loan renewed successfully. New due date: " + newDueDate);
    }

    public static class RenewalConflictException extends RuntimeException {
        public RenewalConflictException(String message) {
            super(message);
        }
    }
}
