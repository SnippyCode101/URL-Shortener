package com.example.urlshortener.service;

import com.example.urlshortener.exception.DomainExceptions.InvalidUrlException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URISyntaxException;

/**
 * Validates incoming long URLs before they are stored.
 *
 * <p>Rules:
 * <ul>
 *   <li>Must be parseable as a URI with http/https scheme</li>
 *   <li>Must not point back at our own domain (prevents redirect loops)</li>
 * </ul>
 */
@Service
public class UrlValidationService {

    private final String selfHost;

    public UrlValidationService(@Value("${app.base-url}") String baseUrl) {
        try {
            this.selfHost = new URI(baseUrl).getHost();
        } catch (URISyntaxException ex) {
            throw new IllegalStateException("Invalid app.base-url configuration: " + baseUrl, ex);
        }
    }

    /**
     * Validates and normalizes the URL, throwing {@link InvalidUrlException} on failure.
     * A trailing slash is stripped for canonicalization.
     */
    public String validateAndNormalize(String rawUrl) {
        String candidate = rawUrl.trim();
        if (candidate.isEmpty()) {
            throw new InvalidUrlException("longUrl must not be blank");
        }

        URI uri;
        try {
            uri = new URI(candidate);
        } catch (URISyntaxException ex) {
            throw new InvalidUrlException("longUrl is not a valid URL: " + candidate);
        }

        String scheme = uri.getScheme();
        if (scheme == null
                || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))) {
            throw new InvalidUrlException("longUrl must use http or https scheme");
        }

        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new InvalidUrlException("longUrl must contain a host");
        }

        // Prevent redirect loops: reject URLs pointing at this service itself.
        if (selfHost != null && (host.equalsIgnoreCase(selfHost) || host.endsWith("." + selfHost))) {
            throw new InvalidUrlException("longUrl must not point back to this shortener service");
        }

        return candidate.endsWith("/") && candidate.length() > 1
                ? candidate.substring(0, candidate.length() - 1)
                : candidate;
    }
}