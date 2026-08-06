package com.example.urlshortener.exception;

import org.springframework.http.HttpStatus;

/**
 * Domain exceptions thrown by the service layer.
 * Each subclass carries an HTTP status mapped by {@link GlobalExceptionHandler}.
 */
public final class DomainExceptions {

    private DomainExceptions() {
    }

    /** Base class for all URL-shortener domain errors. */
    public static class ShortUrlException extends RuntimeException {
        private final HttpStatus status;

        public ShortUrlException(HttpStatus status, String message) {
            super(message);
            this.status = status;
        }

        public HttpStatus getStatus() {
            return status;
        }
    }

    /** Thrown when a custom alias is already in use. */
    public static final class AliasAlreadyExistsException extends ShortUrlException {
        public AliasAlreadyExistsException(String alias) {
            super(HttpStatus.CONFLICT, "Custom alias '" + alias + "' is already taken");
        }
    }

    /** Thrown when the short code does not exist. */
    public static final class ShortUrlNotFoundException extends ShortUrlException {
        public ShortUrlNotFoundException(String shortCode) {
            super(HttpStatus.NOT_FOUND, "Short code '" + shortCode + "' not found");
        }
    }

    /** Thrown when the short URL has expired. */
    public static final class ShortUrlExpiredException extends ShortUrlException {
        public ShortUrlExpiredException(String shortCode) {
            super(HttpStatus.GONE, "Short code '" + shortCode + "' has expired");
        }
    }

    /** Thrown when the long URL fails validation (malformed, loop, or unsupported scheme). */
    public static final class InvalidUrlException extends ShortUrlException {
        public InvalidUrlException(String message) {
            super(HttpStatus.BAD_REQUEST, message);
        }
    }

    /** Thrown when the API key has exhausted its rate-limit tokens. */
    public static final class RateLimitExceededException extends ShortUrlException {
        public RateLimitExceededException(String apiKey) {
            super(HttpStatus.TOO_MANY_REQUESTS,
                    "Rate limit exceeded for API key '" + apiKey + "'. Try again later.");
        }
    }
}
