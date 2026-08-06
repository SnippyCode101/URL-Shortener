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
 * A single click/redirect event recorded for analytics.
 *
 * <p>Written asynchronously on the redirect hot path so that the redirect
 * response is never blocked by analytics persistence.
 */
@Entity
@Table(
        name = "click_events",
        indexes = {
                @Index(name = "idx_click_events_short_code", columnList = "short_code"),
                @Index(name = "idx_click_events_clicked_at", columnList = "clicked_at")
        })
public class ClickEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "short_code", nullable = false, length = 12)
    private String shortCode;

    @Column(name = "clicked_at", nullable = false)
    private Instant clickedAt;

    @Column(name = "referrer", length = 2048)
    private String referrer;

    @Column(name = "user_agent", length = 512)
    private String userAgent;

    /** JPA requires a no-arg constructor. */
    protected ClickEvent() {
    }

    private ClickEvent(Builder builder) {
        this.shortCode = builder.shortCode;
        this.clickedAt = builder.clickedAt;
        this.referrer = builder.referrer;
        this.userAgent = builder.userAgent;
    }

    public Long getId() {
        return id;
    }

    public String getShortCode() {
        return shortCode;
    }

    public Instant getClickedAt() {
        return clickedAt;
    }

    public String getReferrer() {
        return referrer;
    }

    public String getUserAgent() {
        return userAgent;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private String shortCode;
        private Instant clickedAt;
        private String referrer;
        private String userAgent;

        public Builder shortCode(String shortCode) {
            this.shortCode = shortCode;
            return this;
        }

        public Builder clickedAt(Instant clickedAt) {
            this.clickedAt = clickedAt;
            return this;
        }

        public Builder referrer(String referrer) {
            this.referrer = referrer;
            return this;
        }

        public Builder userAgent(String userAgent) {
            this.userAgent = userAgent;
            return this;
        }

        public ClickEvent build() {
            return new ClickEvent(this);
        }
    }
}