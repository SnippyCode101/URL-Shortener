package com.example.urlshortener.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * A shortened URL mapping.
 *
 * <p>Maps to the {@code urls} table. {@code shortCode} is unique and indexed —
 * it is the lookup key for the redirect hot path.
 */
@Entity
@Table(
        name = "urls",
        indexes = {
                @Index(name = "idx_urls_short_code", columnList = "short_code", unique = true),
                @Index(name = "idx_urls_owner_api_key", columnList = "owner_api_key")
        })
public class Url {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "short_code", nullable = false, unique = true, length = 12)
    private String shortCode;

    @Column(name = "long_url", nullable = false, length = 2048)
    private String longUrl;

    @Column(name = "owner_api_key", nullable = false, length = 128)
    private String ownerApiKey;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "is_custom_alias", nullable = false)
    private boolean customAlias;

    /** JPA requires a no-arg constructor. */
    protected Url() {
    }

    private Url(Builder builder) {
        this.shortCode = builder.shortCode;
        this.longUrl = builder.longUrl;
        this.ownerApiKey = builder.ownerApiKey;
        this.createdAt = builder.createdAt;
        this.expiresAt = builder.expiresAt;
        this.customAlias = builder.customAlias;
    }

    public Long getId() {
        return id;
    }

    public String getShortCode() {
        return shortCode;
    }

    public String getLongUrl() {
        return longUrl;
    }

    public String getOwnerApiKey() {
        return ownerApiKey;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public boolean isCustomAlias() {
        return customAlias;
    }

    public boolean isExpired() {
        return expiresAt != null && expiresAt.isBefore(Instant.now());
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private String shortCode;
        private String longUrl;
        private String ownerApiKey;
        private Instant createdAt;
        private Instant expiresAt;
        private boolean customAlias;

        public Builder shortCode(String shortCode) {
            this.shortCode = shortCode;
            return this;
        }

        public Builder longUrl(String longUrl) {
            this.longUrl = longUrl;
            return this;
        }

        public Builder ownerApiKey(String ownerApiKey) {
            this.ownerApiKey = ownerApiKey;
            return this;
        }

        public Builder createdAt(Instant createdAt) {
            this.createdAt = createdAt;
            return this;
        }

        public Builder expiresAt(Instant expiresAt) {
            this.expiresAt = expiresAt;
            return this;
        }

        public Builder customAlias(boolean customAlias) {
            this.customAlias = customAlias;
            return this;
        }

        public Url build() {
            return new Url(this);
        }
    }
}