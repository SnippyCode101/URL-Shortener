package com.example.urlshortener.service;

import com.example.urlshortener.api.dto.ShortenRequest;
import com.example.urlshortener.api.dto.ShortenResponse;
import com.example.urlshortener.cache.UrlCacheService;
import com.example.urlshortener.domain.Url;
import com.example.urlshortener.exception.DomainExceptions.AliasAlreadyExistsException;
import com.example.urlshortener.exception.DomainExceptions.ShortUrlExpiredException;
import com.example.urlshortener.exception.DomainExceptions.ShortUrlNotFoundException;
import com.example.urlshortener.repository.UrlRepository;
import com.example.urlshortener.util.Base62Encoder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Orchestrates the shorten + redirect business rules.
 *
 * <p>Shorten: validates the URL, allocates a unique short code (custom alias or
 * generated base62), and persists it.
 *
 * <p>Resolve: looks up a short code and enforces the expiry contract:
 * 404 for unknown codes, 410 Gone for expired ones.
 */
@Service
public class UrlShortenerService {

    private static final int GENERATED_CODE_LENGTH = 7;
    private static final int MAX_ATTEMPTS = 5;

    private final UrlRepository urlRepository;
    private final UrlValidationService validationService;
    private final UrlCacheService cacheService;
    private final String baseUrl;

    public UrlShortenerService(UrlRepository urlRepository,
                               UrlValidationService validationService,
                               UrlCacheService cacheService,
                               @Value("${app.base-url}") String baseUrl) {
        this.urlRepository = urlRepository;
        this.validationService = validationService;
        this.cacheService = cacheService;
        this.baseUrl = baseUrl;
    }

    @Transactional
    public ShortenResponse shorten(ShortenRequest request, String ownerApiKey) {
        String normalized = validationService.validateAndNormalize(request.longUrl());
        String shortCode = allocateShortCode(request.customAlias());
        Instant now = Instant.now();
        Instant expiresAt = request.expiresInDays() != null
                ? now.plus(request.expiresInDays(), ChronoUnit.DAYS)
                : null;

        Url url = Url.builder()
                .shortCode(shortCode)
                .longUrl(normalized)
                .ownerApiKey(ownerApiKey)
                .createdAt(now)
                .expiresAt(expiresAt)
                .customAlias(request.customAlias() != null)
                .build();

        urlRepository.save(url);

        // Populate the cache so the first redirect after creation is a cache hit.
        cacheService.put(shortCode, normalized);

        return new ShortenResponse(
                buildShortUrl(shortCode),
                shortCode,
                normalized,
                now,
                expiresAt);
    }

    /**
     * Resolves a short code to its long URL, enforcing expiry.
     *
     * <p>Cache-aside flow:
     * <ol>
     *   <li>Check Redis — on hit, return immediately (no DB round-trip).</li>
     *   <li>On miss, load from DB, populate Redis, return.</li>
     *   <li>Unknown codes are negatively cached briefly to protect the DB.</li>
     * </ol>
     * When Redis is unavailable the circuit breaker fails open and we fall back
     * to a pure DB lookup.
     */
    @Transactional(readOnly = true)
    public String resolve(String shortCode) {
        return cacheService.getIfPresent(shortCode).orElseGet(() -> resolveFromDb(shortCode));
    }

    private String resolveFromDb(String shortCode) {
        Url url = urlRepository.findByShortCode(shortCode)
                .orElse(null);
        if (url == null) {
            cacheService.putNegative(shortCode);
            throw new ShortUrlNotFoundException(shortCode);
        }
        if (url.isExpired()) {
            // Do not cache expired codes; they remain consistent with the DB.
            throw new ShortUrlExpiredException(shortCode);
        }
        cacheService.put(shortCode, url.getLongUrl());
        return url.getLongUrl();
    }

    private String allocateShortCode(String customAlias) {
        if (customAlias != null && !customAlias.isBlank()) {
            if (urlRepository.existsByShortCode(customAlias)) {
                throw new AliasAlreadyExistsException(customAlias);
            }
            return customAlias;
        }
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            String candidate = Base62Encoder.generate(GENERATED_CODE_LENGTH);
            if (!urlRepository.existsByShortCode(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Could not allocate a unique short code after "
                + MAX_ATTEMPTS + " attempts");
    }

    private String buildShortUrl(String shortCode) {
        return baseUrl.endsWith("/") ? baseUrl + shortCode : baseUrl + "/" + shortCode;
    }
}