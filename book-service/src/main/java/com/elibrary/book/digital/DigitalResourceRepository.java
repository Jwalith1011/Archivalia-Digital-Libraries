package com.elibrary.book.digital;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface DigitalResourceRepository extends JpaRepository<DigitalResource, Long> {

    @Query("""
        SELECT r FROM DigitalResource r
        WHERE (:query IS NULL OR :query = ''
               OR LOWER(r.title) LIKE LOWER(CONCAT('%', :query, '%'))
               OR LOWER(r.author) LIKE LOWER(CONCAT('%', :query, '%')))
          AND (:category IS NULL OR :category = ''
               OR LOWER(r.category) = LOWER(:category))
          AND (:resourceType IS NULL OR :resourceType = ''
               OR UPPER(r.resourceType) = UPPER(:resourceType))
        """)
    Page<DigitalResource> searchAndFilter(
            @Param("query") String query,
            @Param("category") String category,
            @Param("resourceType") String resourceType,
            Pageable pageable);
}
