package com.elibrary.fine.repository;

import com.elibrary.fine.entity.Fine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FineRepository extends JpaRepository<Fine, Long> {
    Optional<Fine> findByBorrowId(Long borrowId);
    boolean existsByBorrowId(Long borrowId);
    List<Fine> findByUserIdOrderByCreatedAtDesc(Long userId);
    List<Fine> findByFineStatus(String fineStatus);
}