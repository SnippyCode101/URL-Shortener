package com.example.urlshortener.api;

import com.example.urlshortener.api.dto.ShortenRequest;
import com.example.urlshortener.api.dto.ShortenResponse;
import com.example.urlshortener.exception.DomainExceptions.RateLimitExceededException;
import com.example.urlshortener.ratelimit.TokenBucketRateLimiter;
import com.example.urlshortener.service.UrlShortenerService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public REST API for creating short URLs.
 * The shorten endpoint is rate-limited per API key (token bucket).
 */
@RestController
@RequestMapping("/api/v1")
public class UrlApiController {

    private final UrlShortenerService urlShortenerService;
    private final TokenBucketRateLimiter rateLimiter;

    public UrlApiController(UrlShortenerService urlShortenerService,
                            TokenBucketRateLimiter rateLimiter) {
        this.urlShortenerService = urlShortenerService;
        this.rateLimiter = rateLimiter;
    }

    @PostMapping("/shorten")
    @ResponseStatus(HttpStatus.CREATED)
    public ShortenResponse shorten(
            @Valid @RequestBody ShortenRequest request,
            @RequestHeader(value = "X-API-Key", defaultValue = "anonymous") String apiKey) {
        if (!rateLimiter.tryAcquire(apiKey)) {
            throw new RateLimitExceededException(apiKey);
        }
        return urlShortenerService.shorten(request, apiKey);
    }
}
