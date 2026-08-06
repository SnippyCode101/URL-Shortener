package com.example.urlshortener.cache;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;

/**
 * Cache-aside access to short-code → long-URL mappings in Redis.
 *
 * <p>Design decisions:
 * <ul>
 *   <li><b>Cache-aside (lazy load)</b>: miss → read DB → populate Redis. The redirect
 *       hot path hits Redis and avoids a DB round-trip for popular links.</li>
 *   <li><b>Fail-open via Resilience4j circuit breaker</b>: when Redis is down, the
 *       {@code redis} breaker trips OPEN and calls fall through to PostgreSQL instead
 *       of erroring the request. Service degrades, never breaks.</li>
 *   <li><b>Negative caching</b>: unknown codes are cached briefly to protect the DB
 *       from cache-thrash on non-existent codes (returns empty gracefully).</li>
 * </ul>
 */
@Service
public class UrlCacheService {

    private static final Logger log = LoggerFactory.getLogger(UrlCacheService.class);
    private static final String KEY_PREFIX = "url:short:";
    private static final String NEGATIVE_MARKER = "\u0000";

    private final StringRedisTemplate redisTemplate;
    private final Duration ttl;
    private final Duration negativeTtl;

    public UrlCacheService(StringRedisTemplate redisTemplate,
                           @Value("${app.cache-ttl-seconds:86400}") long ttlSeconds) {
        this.redisTemplate = redisTemplate;
        this.ttl = Duration.ofSeconds(ttlSeconds);
        this.negativeTtl = Duration.ofSeconds(30);
    }

    /**
     * Returns the cached long URL for a short code, or {@link Optional#empty()}
     * on miss. Never throws when Redis is unavailable (fail-open).
     */
    @CircuitBreaker(name = "redis", fallbackMethod = "cacheMissFallback")
    public Optional<String> getIfPresent(String shortCode) {
        String cached = redisTemplate.opsForValue().get(KEY_PREFIX + shortCode);
        if (cached == null) {
            return Optional.empty();
        }
        if (NEGATIVE_MARKER.equals(cached)) {
            return Optional.empty();
        }
        return Optional.of(cached);
    }

    /** Populates the cache. Fail-open: log and continue on error. */
    @CircuitBreaker(name = "redis", fallbackMethod = "putFallback")
    public void put(String shortCode, String longUrl) {
        redisTemplate.opsForValue().set(KEY_PREFIX + shortCode, longUrl, ttl);
    }

    /** Caches a known-missing code briefly to protect the DB. */
    @CircuitBreaker(name = "redis", fallbackMethod = "putFallback")
    public void putNegative(String shortCode) {
        redisTemplate.opsForValue().set(KEY_PREFIX + shortCode, NEGATIVE_MARKER, negativeTtl);
    }

    @SuppressWarnings("unused")
    private Optional<String> cacheMissFallback(String shortCode, Throwable ex) {
        log.warn("Redis unavailable for get({}), falling through to DB: {}", shortCode,
                ex.getClass().getSimpleName());
        return Optional.empty();
    }

    @SuppressWarnings("unused")
    private void putFallback(String shortCode, String longUrl, Throwable ex) {
        log.warn("Redis unavailable for put({}), skipping cache write: {}", shortCode,
                ex.getClass().getSimpleName());
    }

    @SuppressWarnings("unused")
    private void putFallback(String shortCode, Throwable ex) {
        log.warn("Redis unavailable for putNegative({}), skipping cache write: {}", shortCode,
                ex.getClass().getSimpleName());
    }
}