package com.example.urlshortener.ratelimit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * In-memory token bucket rate limiter, keyed by API key.
 *
 * <p>Each key has a bucket of {@code capacity} tokens. Tokens refill at
 * {@code refillPerHour} per hour (continuous accumulation). A request consumes
 * one token; requests with an empty bucket are rejected.
 *
 * <p>Thread-safe: per-key state uses volatile updates; CAS on the bucket object.
 * Suitable for a single instance; for multi-instance deployments, replace with
 * a Redis-based limiter (same interface).
 */
@Component
public class TokenBucketRateLimiter {

    private final double refillPerMillis;
    private final int capacity;
    private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();

    public TokenBucketRateLimiter(@Value("${app.rate-limit.capacity:100}") int capacity,
                                  @Value("${app.rate-limit.refill-per-hour:100}") int refillPerHour) {
        this.capacity = capacity;
        this.refillPerMillis = (double) refillPerHour / 3_600_000.0;
    }

    /**
     * Consumes one token for the client, returning true if allowed.
     */
    public boolean tryAcquire(String apiKey) {
        Bucket bucket = buckets.computeIfAbsent(apiKey, k -> new Bucket(capacity, System.currentTimeMillis()));
        return bucket.tryConsume(refillPerMillis);
    }

    /** Per-key bucket state. */
    private static final class Bucket {
        private final long maxTokensNanos;
        private final AtomicLong tokensNanos;
        private volatile long lastRefill;

        Bucket(int capacity, long nowMillis) {
            this.maxTokensNanos = (long) capacity * 1_000_000L;
            this.tokensNanos = new AtomicLong(maxTokensNanos);
            this.lastRefill = nowMillis;
        }

        boolean tryConsume(double refillPerMillis) {
            long now = System.currentTimeMillis();
            refill(now, refillPerMillis);
            long current = tokensNanos.get();
            if (current < 1_000_000L) {
                return false;
            }
            return tokensNanos.compareAndSet(current, current - 1_000_000L);
        }

        private void refill(long nowMillis, double refillPerMillis) {
            long elapsed = nowMillis - lastRefill;
            if (elapsed <= 0) {
                return;
            }
            long addTokens = (long) (elapsed * refillPerMillis * 1_000_000.0);
            if (addTokens <= 0) {
                return;
            }
            lastRefill = nowMillis;
            tokensNanos.accumulateAndGet(addTokens,
                    (cur, add) -> Math.min(maxTokensNanos, cur + add));
        }
    }
}