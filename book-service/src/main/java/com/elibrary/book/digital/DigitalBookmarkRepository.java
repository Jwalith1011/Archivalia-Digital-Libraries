package com.elibrary.book.digital;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DigitalBookmarkRepository extends JpaRepository<DigitalBookmark, Long> {
    List<DigitalBookmark> findByUserIdOrderByCreatedAtDesc(Long userId);
    Optional<DigitalBookmark> findByUserIdAndResourceId(Long userId, Long resourceId);
    boolean existsByUserIdAndResourceId(Long userId, Long resourceId);
    void deleteByResourceId(Long resourceId);
}
