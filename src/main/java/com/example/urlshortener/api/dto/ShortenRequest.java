package com.example.urlshortener.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Request body for POST /api/v1/shorten.
 * URL validation is performed in UrlValidationService (handles loop prevention + normalization).
 */
public record ShortenRequest(
        @NotBlank(message = "longUrl is required")
        @Size(max = 2048, message = "longUrl must be at most 2048 characters")
        String longUrl,

        @Size(min = 3, max = 12, message = "customAlias must be 3-12 characters")
        @Pattern(regexp = "^[A-Za-z0-9_-]+$", message = "customAlias may only contain letters, digits, underscore and hyphen")
        String customAlias,

        Integer expiresInDays
) {
}