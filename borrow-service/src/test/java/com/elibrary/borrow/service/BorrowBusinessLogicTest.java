package com.elibrary.borrow.service;

import com.elibrary.borrow.client.BookClient;
import com.elibrary.borrow.client.FineClient;
import com.elibrary.borrow.dto.BookDTO;
import com.elibrary.borrow.dto.BorrowResponse;
import com.elibrary.borrow.dto.FineCalculateRequest;
import com.elibrary.borrow.entity.BorrowRecord;
import com.elibrary.borrow.repository.BorrowRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BorrowBusinessLogicTest {

    @Mock
    private BorrowRepository borrowRepository;

    @Mock
    private BookClient bookClient;

    @Mock
    private FineClient fineClient;

    private BorrowPolicy borrowPolicy;
    private BorrowService borrowService;

    @BeforeEach
    void setUp() {
        borrowPolicy = new BorrowPolicy();
        borrowService = new BorrowService(borrowRepository, bookClient, fineClient, borrowPolicy);
    }

    private BookDTO availableBook(Long id, int available) {
        BookDTO b = new BookDTO();
        b.setId(id);
        b.setTitle("Academic Resource #" + id);
        b.setTotalCopies(5);
        b.setAvailableCopies(available);
        return b;
    }

    @Test
    void roleSpecificLoanPeriods_applyCorrectDueDates() {
        when(borrowRepository.countByUserIdAndStatusIn(any(), anyCollection())).thenReturn(0L);
        when(borrowRepository.existsByUserIdAndBookIdAndStatusIn(any(), any(), anyCollection())).thenReturn(false);
        when(bookClient.getBookById(1L)).thenReturn(availableBook(1L, 3));
        when(bookClient.reduceStock(1L)).thenReturn(availableBook(1L, 2));
        when(borrowRepository.save(any(BorrowRecord.class))).thenAnswer(inv -> {
            BorrowRecord r = inv.getArgument(0);
            r.setId(1L);
            return r;
        });

        LocalDate today = LocalDate.now();

        BorrowResponse student = borrowService.checkout(10L, 1L, "ROLE_STUDENT");
        assertEquals(today.plusDays(14), student.getDueDate());

        BorrowResponse faculty = borrowService.checkout(11L, 1L, "ROLE_FACULTY");
        assertEquals(today.plusDays(30), faculty.getDueDate());

        BorrowResponse researcher = borrowService.checkout(12L, 1L, "ROLE_RESEARCHER");
        assertEquals(today.plusDays(30), researcher.getDueDate());

        BorrowResponse librarian = borrowService.checkout(13L, 1L, "ROLE_LIBRARIAN");
        assertEquals(today.plusDays(14), librarian.getDueDate());

        BorrowResponse superAdmin = borrowService.checkout(14L, 1L, "ROLE_SUPER_ADMIN");
        assertEquals(today.plusDays(14), superAdmin.getDueDate());
    }

    @Test
    void roleSpecificLoanLimits_rejectWhenMaxActiveLoansReached() {
        when(borrowRepository.countByUserIdAndStatusIn(eq(10L), anyCollection())).thenReturn(3L);
        IllegalStateException studentEx = assertThrows(IllegalStateException.class,
                () -> borrowService.checkout(10L, 1L, "ROLE_STUDENT"));
        assertTrue(studentEx.getMessage().contains("3/3"));

        when(borrowRepository.countByUserIdAndStatusIn(eq(11L), anyCollection())).thenReturn(5L);
        IllegalStateException facultyEx = assertThrows(IllegalStateException.class,
                () -> borrowService.checkout(11L, 1L, "ROLE_FACULTY"));
        assertTrue(facultyEx.getMessage().contains("5/5"));

        when(borrowRepository.countByUserIdAndStatusIn(eq(12L), anyCollection())).thenReturn(5L);
        IllegalStateException researcherEx = assertThrows(IllegalStateException.class,
                () -> borrowService.checkout(12L, 1L, "ROLE_RESEARCHER"));
        assertTrue(researcherEx.getMessage().contains("5/5"));

        when(borrowRepository.countByUserIdAndStatusIn(eq(13L), anyCollection())).thenReturn(5L);
        IllegalStateException staffEx = assertThrows(IllegalStateException.class,
                () -> borrowService.checkout(13L, 1L, "ROLE_LIBRARIAN"));
        assertTrue(staffEx.getMessage().contains("5/5"));

        verifyNoInteractions(bookClient);
    }

    @Test
    void duplicateActiveBorrowing_isRejectedWithoutCallingBookService() {
        when(borrowRepository.countByUserIdAndStatusIn(eq(10L), anyCollection())).thenReturn(1L);
        when(borrowRepository.existsByUserIdAndBookIdAndStatusIn(eq(10L), eq(1L), anyCollection())).thenReturn(true);

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> borrowService.checkout(10L, 1L, "ROLE_STUDENT"));
        assertTrue(ex.getMessage().contains("already have an active loan"));
        verifyNoInteractions(bookClient);
    }

    @Test
    void zeroOrNegativeStockCheckout_isRejected() {
        when(borrowRepository.countByUserIdAndStatusIn(eq(10L), anyCollection())).thenReturn(0L);
        when(borrowRepository.existsByUserIdAndBookIdAndStatusIn(eq(10L), eq(1L), anyCollection())).thenReturn(false);
        when(bookClient.getBookById(1L)).thenReturn(availableBook(1L, 0));

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> borrowService.checkout(10L, 1L, "ROLE_STUDENT"));
        assertTrue(ex.getMessage().contains("out of stock"));
        verify(bookClient, never()).reduceStock(any());
    }

    @Test
    void checkoutPersistenceFailure_restoresStockOnceAsCompensation() {
        when(borrowRepository.countByUserIdAndStatusIn(eq(10L), anyCollection())).thenReturn(0L);
        when(borrowRepository.existsByUserIdAndBookIdAndStatusIn(eq(10L), eq(1L), anyCollection())).thenReturn(false);
        when(bookClient.getBookById(1L)).thenReturn(availableBook(1L, 2));
        when(bookClient.reduceStock(1L)).thenReturn(availableBook(1L, 1));
        when(borrowRepository.save(any(BorrowRecord.class))).thenThrow(new RuntimeException("DB write failed"));

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> borrowService.checkout(10L, 1L, "ROLE_STUDENT"));
        assertTrue(ex.getMessage().contains("book stock has been restored"));
        verify(bookClient, times(1)).restoreStock(1L);
    }

    @Test
    void returnBook_stockRestorationFailure_doesNotMarkReturned() {
        BorrowRecord record = new BorrowRecord(10L, 1L, "Effective Java",
                LocalDate.now().minusDays(2), LocalDate.now().plusDays(12), "BORROWED");
        record.setId(50L);

        when(borrowRepository.findById(50L)).thenReturn(Optional.of(record));
        when(bookClient.restoreStock(1L)).thenThrow(new RuntimeException("Book service down"));

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> borrowService.returnBook(50L, 10L, false));
        assertTrue(ex.getMessage().contains("loan remains active"));
        assertEquals("BORROWED", record.getStatus());
        verify(borrowRepository, never()).save(any());
    }

    @Test
    void returnBook_overdueFineCalculationFailure_abortsAndCompensatesStock() {
        BorrowRecord overdue = new BorrowRecord(10L, 1L, "Effective Java",
                LocalDate.now().minusDays(20), LocalDate.now().minusDays(6), "BORROWED");
        overdue.setId(51L);

        when(borrowRepository.findById(51L)).thenReturn(Optional.of(overdue));
        when(bookClient.restoreStock(1L)).thenReturn(availableBook(1L, 3));
        when(fineClient.calculateFine(any(FineCalculateRequest.class)))
                .thenThrow(new RuntimeException("Fine service unavailable"));

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> borrowService.returnBook(51L, 10L, false));
        assertTrue(ex.getMessage().contains("overdue fine calculation failed"));
        assertEquals("BORROWED", overdue.getStatus());
        verify(bookClient, times(1)).reduceStock(1L);
        verify(borrowRepository, never()).save(any());
    }

    @Test
    void markOverdueLoans_andGetActiveBorrowings_includesBothBorrowedAndOverdue() {
        when(borrowRepository.markOverdueLoans(LocalDate.now())).thenReturn(2);
        int updated = borrowService.markOverdueLoans();
        assertEquals(2, updated);

        BorrowRecord active = new BorrowRecord(10L, 1L, "Book A", LocalDate.now(), LocalDate.now().plusDays(14), "BORROWED");
        BorrowRecord overdue = new BorrowRecord(11L, 2L, "Book B", LocalDate.now().minusDays(20), LocalDate.now().minusDays(6), "OVERDUE");
        when(borrowRepository.findByStatusIn(List.of("BORROWED", "OVERDUE"))).thenReturn(List.of(active, overdue));

        List<BorrowResponse> activeList = borrowService.getActiveBorrowings();
        assertEquals(2, activeList.size());
        assertEquals("OVERDUE", activeList.get(1).getStatus());
    }
}
