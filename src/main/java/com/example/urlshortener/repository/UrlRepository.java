package com.example.urlshortener.repository;

import com.example.urlshortener.domain.Url;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

/**
 * Data access for {@link Url}.
 */
public interface UrlRepository extends JpaRepository<Url, Long> {

    Optional<Url> findByShortCode(String shortCode);

    boolean existsByShortCode(String shortCode);

    /**
     * Fast existence check on the unique index, returning only the long URL —
     * used by the redirect hot path to avoid hydrating the full entity.
     */
    @Query("select u.longUrl from Url u where u.shortCode = :shortCode")
    Optional<String> findLongUrlByShortCode(@Param("shortCode") String shortCode);
}