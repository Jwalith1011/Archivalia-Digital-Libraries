package com.elibrary.borrow.service;

import com.elibrary.borrow.client.BookClient;
import com.elibrary.borrow.dto.BookDTO;
import com.elibrary.borrow.entity.BookReservation;
import com.elibrary.borrow.exception.ServiceUnavailableException;
import com.elibrary.borrow.repository.BookReservationRepository;
import com.elibrary.borrow.repository.BorrowRepository;
import feign.FeignException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class ReservationService {

    public static final List<String> ACTIVE_RESERVATION_STATUSES = List.of("WAITING", "NOTIFIED");
    private static final List<String> ACTIVE_LOAN_STATUSES = List.of("BORROWED", "OVERDUE");

    private final BookReservationRepository reservationRepository;
    private final BorrowRepository borrowRepository;
    private final BookClient bookClient;
    private final NotificationService notificationService;

    public ReservationService(BookReservationRepository reservationRepository,
                              BorrowRepository borrowRepository,
                              BookClient bookClient,
                              NotificationService notificationService) {
        this.reservationRepository = reservationRepository;
        this.borrowRepository = borrowRepository;
        this.bookClient = bookClient;
        this.notificationService = notificationService;
    }

    @Transactional
    public BookReservation reserveBook(Long userId, Long bookId) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID is required to reserve a book");
        }

        BookDTO book;
        try {
            book = bookClient.getBookById(bookId);
        } catch (FeignException.NotFound e) {
            throw new IllegalArgumentException("Book not found with ID: " + bookId);
        } catch (Exception e) {
            throw new ServiceUnavailableException("Book service is currently unavailable. Please try again later.", e);
        }

        if (book == null) {
            throw new IllegalArgumentException("Book not found with ID: " + bookId);
        }

        if (book.getAvailableCopies() > 0) {
            throw new IllegalStateException(
                    "Copies of '" + book.getTitle() + "' are currently available (" + book.getAvailableCopies() + "). Please borrow the book directly instead of placing a reservation.");
        }

        if (borrowRepository.existsByUserIdAndBookIdAndStatusIn(userId, bookId, ACTIVE_LOAN_STATUSES)) {
            throw new IllegalStateException("You already have an active loan for this book.");
        }

        if (reservationRepository.existsByUserIdAndBookIdAndStatusIn(userId, bookId, ACTIVE_RESERVATION_STATUSES)) {
            throw new IllegalStateException("You already have an active reservation for this book.");
        }

        BookReservation reservation = new BookReservation();
        reservation.setUserId(userId);
        reservation.setBookId(bookId);
        reservation.setBookTitle(book.getTitle());
        reservation.setStatus("WAITING");
        return reservationRepository.save(reservation);
    }

    @Transactional
    public Optional<BookReservation> notifyNextEligibleUser(Long bookId, String bookTitle) {
        Optional<BookReservation> nextOpt = reservationRepository
                .findFirstByBookIdAndStatusOrderByCreatedAtAscIdAsc(bookId, "WAITING");
        if (nextOpt.isEmpty()) {
            return Optional.empty();
        }
        BookReservation next = nextOpt.get();
        next.setStatus("NOTIFIED");
        next.setNotifiedAt(LocalDateTime.now());
        BookReservation saved = reservationRepository.save(next);

        String titleLabel = (bookTitle != null && !bookTitle.isBlank()) ? bookTitle : saved.getBookTitle();
        notificationService.createNotification(
                saved.getUserId(),
                "RESERVATION_AVAILABLE",
                "Reserved Book Available",
                "A copy of '" + titleLabel + "' is now available for you to borrow.",
                saved.getId()
        );
        return Optional.of(saved);
    }

    @Transactional
    public BookReservation notifyReservationManually(Long reservationId) {
        BookReservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new IllegalArgumentException("Reservation not found with ID: " + reservationId));
        if (!"WAITING".equalsIgnoreCase(reservation.getStatus())) {
            throw new IllegalStateException("Only WAITING reservations can be notified.");
        }
        reservation.setStatus("NOTIFIED");
        reservation.setNotifiedAt(LocalDateTime.now());
        BookReservation saved = reservationRepository.save(reservation);
        notificationService.createNotification(
                saved.getUserId(),
                "RESERVATION_AVAILABLE",
                "Reserved Book Available",
                "A copy of '" + saved.getBookTitle() + "' is now ready for checkout.",
                saved.getId()
        );
        return saved;
    }

    @Transactional
    public void fulfillUserReservationIfPresent(Long userId, Long bookId) {
        reservationRepository
                .findFirstByUserIdAndBookIdAndStatusOrderByCreatedAtAscIdAsc(userId, bookId, "NOTIFIED")
                .ifPresent(res -> {
                    res.setStatus("FULFILLED");
                    reservationRepository.save(res);
                });
    }

    @Transactional
    public BookReservation cancelReservation(Long reservationId, Long authenticatedUserId, boolean isPrivilegedStaff) {
        BookReservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new IllegalArgumentException("Reservation not found with ID: " + reservationId));

        if (!isPrivilegedStaff && (authenticatedUserId == null || !authenticatedUserId.equals(reservation.getUserId()))) {
            throw new AccessDeniedException("Access denied: You can only cancel your own reservations");
        }

        if ("CANCELLED".equalsIgnoreCase(reservation.getStatus()) || "FULFILLED".equalsIgnoreCase(reservation.getStatus())) {
            throw new IllegalStateException("Reservation is already " + reservation.getStatus().toLowerCase());
        }

        boolean wasNotified = "NOTIFIED".equalsIgnoreCase(reservation.getStatus());
        reservation.setStatus("CANCELLED");
        BookReservation saved = reservationRepository.save(reservation);

        notificationService.createNotification(
                saved.getUserId(),
                "RESERVATION_CANCELLED",
                "Reservation Cancelled",
                "Your reservation for '" + saved.getBookTitle() + "' has been cancelled.",
                saved.getId()
        );

        if (wasNotified) {
            notifyNextEligibleUser(saved.getBookId(), saved.getBookTitle());
        }

        return saved;
    }

    public List<BookReservation> getUserReservations(Long userId) {
        return reservationRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    public List<BookReservation> getAllReservations() {
        return reservationRepository.findAllByOrderByCreatedAtDesc();
    }
}
