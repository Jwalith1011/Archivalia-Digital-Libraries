package com.elibrary.borrow.repository;

import com.elibrary.borrow.entity.BookReservation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface BookReservationRepository extends JpaRepository<BookReservation, Long> {
    boolean existsByUserIdAndBookIdAndStatusIn(Long userId, Long bookId, Collection<String> statuses);
    boolean existsByBookIdAndUserIdNotAndStatusIn(Long bookId, Long userId, Collection<String> statuses);
    Optional<BookReservation> findFirstByBookIdAndStatusOrderByCreatedAtAscIdAsc(Long bookId, String status);
    Optional<BookReservation> findFirstByUserIdAndBookIdAndStatusOrderByCreatedAtAscIdAsc(Long userId, Long bookId, String status);
    List<BookReservation> findByBookIdAndStatusOrderByCreatedAtAscIdAsc(Long bookId, String status);
    List<BookReservation> findByUserIdOrderByCreatedAtDesc(Long userId);
    List<BookReservation> findAllByOrderByCreatedAtDesc();
}
