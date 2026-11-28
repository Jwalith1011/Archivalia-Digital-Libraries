package com.elibrary.borrow.service;

import com.elibrary.borrow.client.BookClient;
import com.elibrary.borrow.client.FineClient;
import com.elibrary.borrow.dto.BookDTO;
import com.elibrary.borrow.dto.BorrowResponse;
import com.elibrary.borrow.dto.FineCalculateRequest;
import com.elibrary.borrow.dto.FineDTO;
import com.elibrary.borrow.entity.BorrowRecord;
import com.elibrary.borrow.exception.ServiceUnavailableException;
import com.elibrary.borrow.repository.BorrowRepository;
import feign.FeignException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class BorrowService {

    private static final List<String> ACTIVE_STATUSES = List.of("BORROWED", "OVERDUE");

    private final BorrowRepository borrowRepository;
    private final BookClient bookClient;
    private final FineClient fineClient;
    private final BorrowPolicy borrowPolicy;
    private ReservationService reservationService;

    public BorrowService(BorrowRepository borrowRepository,
                         BookClient bookClient,
                         FineClient fineClient,
                         BorrowPolicy borrowPolicy) {
        this.borrowRepository = borrowRepository;
        this.bookClient = bookClient;
        this.fineClient = fineClient;
        this.borrowPolicy = borrowPolicy;
    }

    @Autowired(required = false)
    public void setReservationService(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    public BorrowResponse checkout(Long userId, Long bookId) {
        return checkout(userId, bookId, "ROLE_STUDENT");
    }

    public BorrowResponse checkout(Long userId, Long bookId, String role) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID is required to borrow a book");
        }

        // 1. Enforce role-based active loan limit
        int maxLoans = borrowPolicy.getMaxActiveLoansForRole(role);
        long currentActive = borrowRepository.countByUserIdAndStatusIn(userId, ACTIVE_STATUSES);
        if (currentActive >= maxLoans) {
            throw new IllegalStateException("Active loan limit reached (" + currentActive + "/" + maxLoans + "). Please return a book before borrowing another.");
        }

        // 2. Prevent duplicate active loan for the same book
        if (borrowRepository.existsByUserIdAndBookIdAndStatusIn(userId, bookId, ACTIVE_STATUSES)) {
            throw new IllegalStateException("You already have an active loan for this book.");
        }

        // 3. Fetch book details via OpenFeign from BOOK-SERVICE
        BookDTO book;
        try {
            book = bookClient.getBookById(bookId);
        } catch (FeignException.NotFound e) {
            throw new IllegalArgumentException("Book not found with ID: " + bookId);
        } catch (FeignException e) {
            throw new ServiceUnavailableException("Book service is currently unavailable. Please try again later.", e);
        } catch (Exception e) {
            throw new ServiceUnavailableException("Book service is currently unavailable. Please try again later.", e);
        }

        if (book == null) {
            throw new IllegalArgumentException("Book not found with ID: " + bookId);
        }

        // 4. Reject zero or negative stock
        if (book.getAvailableCopies() <= 0) {
            throw new IllegalStateException("Book '" + book.getTitle() + "' is currently out of stock");
        }

        // 5. Atomically decrement stock in BOOK-SERVICE via OpenFeign
        boolean stockReduced = false;
        try {
            bookClient.reduceStock(bookId);
            stockReduced = true;
        } catch (FeignException.NotFound e) {
            throw new IllegalArgumentException("Book not found with ID: " + bookId);
        } catch (FeignException.BadRequest e) {
            throw new IllegalStateException("Book '" + book.getTitle() + "' is currently out of stock");
        } catch (Exception e) {
            throw new ServiceUnavailableException("Book service is currently unavailable while updating stock. Please try again later.", e);
        }

        // 6. Persist borrowing record with compensating stock restoration on failure
        int loanDays = borrowPolicy.getLoanDaysForRole(role);
        LocalDate today = LocalDate.now();
        LocalDate dueDate = today.plusDays(loanDays);

        BorrowRecord record = new BorrowRecord(
                userId,
                bookId,
                book.getTitle(),
                today,
                dueDate,
                "BORROWED"
        );

        try {
            BorrowRecord saved = borrowRepository.save(record);
            if (reservationService != null) {
                reservationService.fulfillUserReservationIfPresent(userId, bookId);
            }
            return BorrowResponse.fromEntity(saved, "Book checked out successfully. Due date: " + dueDate);
        } catch (Exception saveEx) {
            if (stockReduced) {
                try {
                    bookClient.restoreStock(bookId);
                } catch (Exception restoreEx) {
                    throw new IllegalStateException(
                            "Checkout failed while saving borrowing record, and compensating stock restoration also failed: " + restoreEx.getMessage(),
                            saveEx);
                }
            }
            throw new IllegalStateException("Checkout failed while saving borrowing record; book stock has been restored.", saveEx);
        }
    }

    public BorrowResponse returnBook(Long borrowId, Long authenticatedUserId, boolean isPrivilegedStaff) {
        BorrowRecord record = borrowRepository.findById(borrowId)
                .orElseThrow(() -> new IllegalArgumentException("Borrow record not found with ID: " + borrowId));

        if (!isPrivilegedStaff && (authenticatedUserId == null || !authenticatedUserId.equals(record.getUserId()))) {
            throw new AccessDeniedException("Access denied: You can only return your own borrowed books");
        }

        if ("RETURNED".equalsIgnoreCase(record.getStatus())) {
            throw new IllegalStateException("Book has already been returned on " + record.getReturnDate());
        }

        // 1. Restore stock in BOOK-SERVICE first; do NOT mark RETURNED if this fails
        try {
            bookClient.restoreStock(record.getBookId());
        } catch (Exception e) {
            throw new ServiceUnavailableException("Book service is currently unavailable; loan remains active: " + e.getMessage(), e);
        }

        // 2. Check for overdue and invoke FINE-SERVICE; do NOT silently swallow failures
        LocalDate today = LocalDate.now();
        Double fineAmount = null;
        Integer daysOverdue = null;
        String returnMessage = "Book returned successfully on time. No fine incurred.";

        if (today.isAfter(record.getDueDate())) {
            long diff = ChronoUnit.DAYS.between(record.getDueDate(), today);
            daysOverdue = (int) diff;
            try {
                FineDTO fine = fineClient.calculateFine(new FineCalculateRequest(record.getId(), record.getUserId(), daysOverdue));
                if (fine == null) {
                    throw new ServiceUnavailableException("Fine service returned an empty response");
                }
                fineAmount = fine.getFineAmount();
                returnMessage = "Book returned overdue by " + daysOverdue + " day(s). Fine incurred: $" + String.format("%.2f", fineAmount) + " (UNPAID)";
            } catch (Exception e) {
                // Compensate restored stock so the return can be safely retried without inflating stock
                try {
                    bookClient.reduceStock(record.getBookId());
                } catch (Exception ignored) {
                }
                throw new ServiceUnavailableException("Return aborted: overdue fine calculation failed: " + e.getMessage(), e);
            }
        }

        // 3. Finalize RETURNED state only after stock restoration and any fine calculation succeed
        record.setReturnDate(today);
        record.setStatus("RETURNED");
        BorrowRecord updated = borrowRepository.save(record);
        if (reservationService != null) {
            reservationService.notifyNextEligibleUser(updated.getBookId(), updated.getBookTitle());
        }
        return BorrowResponse.fromEntity(updated, returnMessage, fineAmount, daysOverdue);
    }

    @Scheduled(cron = "${borrow.overdue.cron:0 0 * * * *}")
    @Transactional
    public int markOverdueLoans() {
        return borrowRepository.markOverdueLoans(LocalDate.now());
    }

    public List<BorrowResponse> getUserHistory(Long userId) {
        return borrowRepository.findByUserIdOrderByBorrowDateDesc(userId)
                .stream()
                .map(r -> BorrowResponse.fromEntity(r, null))
                .collect(Collectors.toList());
    }

    public Page<BorrowResponse> getUserHistoryPaged(Long userId, Pageable pageable) {
        return borrowRepository.findByUserId(userId, pageable)
                .map(r -> BorrowResponse.fromEntity(r, null));
    }

    public List<BorrowResponse> getActiveBorrowings() {
        return borrowRepository.findByStatusIn(ACTIVE_STATUSES)
                .stream()
                .map(r -> BorrowResponse.fromEntity(r, null))
                .collect(Collectors.toList());
    }

    public Page<BorrowResponse> getActiveBorrowingsPaged(Pageable pageable) {
        return borrowRepository.findByStatusIn(ACTIVE_STATUSES, pageable)
                .map(r -> BorrowResponse.fromEntity(r, null));
    }
}
