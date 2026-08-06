package com.example.urlshortener.api.dto;

import java.time.Instant;

/**
 * Response body for POST /api/v1/shorten.
 */
public record ShortenResponse(
        String shortUrl,
        String shortCode,
        String longUrl,
        Instant createdAt,
        Instant expiresAt
) {
}