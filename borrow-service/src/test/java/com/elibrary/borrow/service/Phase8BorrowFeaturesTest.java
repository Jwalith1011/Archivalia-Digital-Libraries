package com.elibrary.borrow.service;

import com.elibrary.borrow.client.BookClient;
import com.elibrary.borrow.dto.BookDTO;
import com.elibrary.borrow.dto.BorrowResponse;
import com.elibrary.borrow.entity.BookReservation;
import com.elibrary.borrow.entity.BorrowRecord;
import com.elibrary.borrow.entity.Notification;
import com.elibrary.borrow.repository.BookReservationRepository;
import com.elibrary.borrow.repository.BorrowRepository;
import com.elibrary.borrow.repository.NotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class Phase8BorrowFeaturesTest {

    @Mock
    private BookReservationRepository reservationRepository;

    @Mock
    private BorrowRepository borrowRepository;

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private BookClient bookClient;

    private BorrowPolicy borrowPolicy;
    private NotificationService notificationService;
    private ReservationService reservationService;
    private LoanRenewalService loanRenewalService;

    @BeforeEach
    void setUp() {
        borrowPolicy = new BorrowPolicy();
        notificationService = new NotificationService(notificationRepository, borrowRepository, borrowPolicy);
        reservationService = new ReservationService(reservationRepository, borrowRepository, bookClient, notificationService);
        loanRenewalService = new LoanRenewalService(borrowRepository, reservationRepository, borrowPolicy, notificationService);
    }

    @Test
    void reserveBook_whenCopiesAvailable_rejectsAndExplainsBorrowingOption() {
        BookDTO available = new BookDTO();
        available.setId(1L);
        available.setTitle("Clean Architecture");
        available.setAvailableCopies(2);
        when(bookClient.getBookById(1L)).thenReturn(available);

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> reservationService.reserveBook(10L, 1L));
        assertTrue(ex.getMessage().contains("available"));
        assertTrue(ex.getMessage().contains("borrow"));
        verify(reservationRepository, never()).save(any());
    }

    @Test
    void reserveBook_whenUnavailable_createsWaitingReservationAndRejectsDuplicate() {
        BookDTO unavailable = new BookDTO();
        unavailable.setId(2L);
        unavailable.setTitle("Distributed Systems");
        unavailable.setAvailableCopies(0);
        when(bookClient.getBookById(2L)).thenReturn(unavailable);
        when(borrowRepository.existsByUserIdAndBookIdAndStatusIn(eq(10L), eq(2L), anyCollection())).thenReturn(false);
        when(reservationRepository.existsByUserIdAndBookIdAndStatusIn(eq(10L), eq(2L), anyCollection()))
                .thenReturn(false)
                .thenReturn(true);
        when(reservationRepository.save(any(BookReservation.class))).thenAnswer(inv -> {
            BookReservation r = inv.getArgument(0);
            r.setId(50L);
            return r;
        });

        BookReservation created = reservationService.reserveBook(10L, 2L);
        assertEquals("WAITING", created.getStatus());
        assertEquals(10L, created.getUserId());

        assertThrows(IllegalStateException.class, () -> reservationService.reserveBook(10L, 2L));
    }

    @Test
    void notifyNextEligibleUser_notifiesFirstWaitingInFifoOrder() {
        BookReservation first = new BookReservation();
        first.setId(101L);
        first.setUserId(21L);
        first.setBookId(2L);
        first.setBookTitle("Distributed Systems");
        first.setStatus("WAITING");

        when(reservationRepository.findFirstByBookIdAndStatusOrderByCreatedAtAscIdAsc(2L, "WAITING"))
                .thenReturn(Optional.of(first));
        when(reservationRepository.save(any(BookReservation.class))).thenAnswer(inv -> inv.getArgument(0));
        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));

        Optional<BookReservation> notified = reservationService.notifyNextEligibleUser(2L, "Distributed Systems");
        assertTrue(notified.isPresent());
        assertEquals("NOTIFIED", notified.get().getStatus());
        assertNotNull(notified.get().getNotifiedAt());

        ArgumentCaptor<Notification> notifCaptor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(notifCaptor.capture());
        assertEquals(21L, notifCaptor.getValue().getUserId());
        assertEquals("RESERVATION_AVAILABLE", notifCaptor.getValue().getType());
    }

    @Test
    void cancelReservation_enforcesOwnership() {
        BookReservation res = new BookReservation();
        res.setId(101L);
        res.setUserId(21L);
        res.setBookId(2L);
        res.setBookTitle("Distributed Systems");
        res.setStatus("WAITING");
        when(reservationRepository.findById(101L)).thenReturn(Optional.of(res));

        assertThrows(AccessDeniedException.class,
                () -> reservationService.cancelReservation(101L, 99L, false));
    }

    @Test
    void renewLoan_succeedsAndExtendsDueDate() {
        BorrowRecord loan = new BorrowRecord(10L, 3L, "Algorithms", LocalDate.now().minusDays(5), LocalDate.now().plusDays(9), "BORROWED");
        loan.setId(77L);
        loan.setRenewalCount(0);

        when(borrowRepository.findById(77L)).thenReturn(Optional.of(loan));
        when(reservationRepository.existsByBookIdAndUserIdNotAndStatusIn(eq(3L), eq(10L), anyCollection())).thenReturn(false);
        when(borrowRepository.save(any(BorrowRecord.class))).thenAnswer(inv -> inv.getArgument(0));
        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));

        LocalDate expectedDue = loan.getDueDate().plusDays(borrowPolicy.getRenewalDays());
        BorrowResponse renewed = loanRenewalService.renewLoan(77L, 10L, false);

        assertEquals(expectedDue, renewed.getDueDate());
        assertEquals(1, renewed.getRenewalCount());
        verify(notificationRepository).save(any(Notification.class));
    }

    @Test
    void renewLoan_blockedWhenAnotherUserHasActiveReservation() {
        BorrowRecord loan = new BorrowRecord(10L, 3L, "Algorithms", LocalDate.now().minusDays(5), LocalDate.now().plusDays(9), "BORROWED");
        loan.setId(78L);

        when(borrowRepository.findById(78L)).thenReturn(Optional.of(loan));
        when(reservationRepository.existsByBookIdAndUserIdNotAndStatusIn(eq(3L), eq(10L), anyCollection())).thenReturn(true);

        assertThrows(LoanRenewalService.RenewalConflictException.class,
                () -> loanRenewalService.renewLoan(78L, 10L, false));
    }

    @Test
    void renewLoan_blockedWhenLimitReachedOrOverdue() {
        BorrowRecord maxed = new BorrowRecord(10L, 3L, "Algorithms", LocalDate.now().minusDays(5), LocalDate.now().plusDays(5), "BORROWED");
        maxed.setId(79L);
        maxed.setRenewalCount(2);
        when(borrowRepository.findById(79L)).thenReturn(Optional.of(maxed));

        assertThrows(IllegalStateException.class, () -> loanRenewalService.renewLoan(79L, 10L, false));

        BorrowRecord overdue = new BorrowRecord(10L, 4L, "OS", LocalDate.now().minusDays(20), LocalDate.now().minusDays(2), "OVERDUE");
        overdue.setId(80L);
        when(borrowRepository.findById(80L)).thenReturn(Optional.of(overdue));

        assertThrows(IllegalStateException.class, () -> loanRenewalService.renewLoan(80L, 10L, false));
    }

    @Test
    void scheduledDueNotifications_avoidsDuplicates() {
        BorrowRecord dueSoon = new BorrowRecord(10L, 5L, "Compilers", LocalDate.now().minusDays(12), LocalDate.now().plusDays(2), "BORROWED");
        dueSoon.setId(90L);

        when(borrowRepository.findByStatusIn(anyCollection())).thenReturn(List.of(dueSoon));
        when(notificationRepository.existsByDedupKey("DUE_SOON:90:" + dueSoon.getDueDate()))
                .thenReturn(false)
                .thenReturn(true);
        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));

        int firstRun = notificationService.generateDueAndOverdueNotifications();
        int secondRun = notificationService.generateDueAndOverdueNotifications();

        assertEquals(1, firstRun);
        assertEquals(0, secondRun);
        verify(notificationRepository, times(1)).save(any(Notification.class));
    }
}
