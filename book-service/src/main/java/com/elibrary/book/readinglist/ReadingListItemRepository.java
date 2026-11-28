package com.elibrary.book.readinglist;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReadingListItemRepository extends JpaRepository<ReadingListItem, Long> {
    List<ReadingListItem> findByReadingListIdOrderByAddedAtDesc(Long readingListId);
    boolean existsByReadingListIdAndItemTypeAndItemId(Long readingListId, String itemType, Long itemId);
    void deleteByReadingListId(Long readingListId);

    @Query("SELECT i FROM ReadingListItem i JOIN ReadingList l ON i.readingListId = l.id WHERE l.userId = :userId")
    List<ReadingListItem> findAllByUserId(@Param("userId") Long userId);
}
