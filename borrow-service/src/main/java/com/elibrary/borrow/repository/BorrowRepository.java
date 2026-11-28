package com.elibrary.borrow.repository;

import com.elibrary.borrow.entity.BorrowRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

@Repository
public interface BorrowRepository extends JpaRepository<BorrowRecord, Long> {
    List<BorrowRecord> findByUserIdOrderByBorrowDateDesc(Long userId);
    Page<BorrowRecord> findByUserId(Long userId, Pageable pageable);
    List<BorrowRecord> findByStatus(String status);
    List<BorrowRecord> findByStatusIn(Collection<String> statuses);
    Page<BorrowRecord> findByStatusIn(Collection<String> statuses, Pageable pageable);
    List<BorrowRecord> findByUserIdAndStatus(Long userId, String status);
    long countByUserIdAndStatusIn(Long userId, Collection<String> statuses);
    boolean existsByUserIdAndBookIdAndStatusIn(Long userId, Long bookId, Collection<String> statuses);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE BorrowRecord r SET r.status = 'OVERDUE' WHERE r.status = 'BORROWED' AND r.dueDate < :today")
    int markOverdueLoans(@Param("today") LocalDate today);
}
