package com.example.urlshortener.repository;

import com.example.urlshortener.domain.ClickEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

/**
 * Data access for {@link ClickEvent}.
 */
public interface ClickEventRepository extends JpaRepository<ClickEvent, Long> {

    long countByShortCode(String shortCode);

    /** Recent clicks for a short code. Uses a native LIMIT (PostgreSQL-compatible). */
    @Query("select c from ClickEvent c where c.shortCode = :shortCode " +
            "order by c.clickedAt desc limit :limit")
    List<ClickEvent> findRecent(@Param("shortCode") String shortCode,
                                @Param("limit") int limit);

    List<ClickEvent> findByShortCodeAndClickedAtBetweenOrderByClickedAtDesc(
            String shortCode, Instant from, Instant to);
}
