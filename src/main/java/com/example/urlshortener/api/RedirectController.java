package com.example.urlshortener.api;

import com.example.urlshortener.analytics.AsyncClickRecorder;
import com.example.urlshortener.service.UrlShortenerService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.view.RedirectView;

/**
 * The redirect hot path: GET /{shortCode} → 301 to the long URL.
 * The click is recorded asynchronously so analytics never blocks the redirect.
 */
@RestController
public class RedirectController {

    private final UrlShortenerService urlShortenerService;
    private final AsyncClickRecorder clickRecorder;

    public RedirectController(UrlShortenerService urlShortenerService,
                              AsyncClickRecorder clickRecorder) {
        this.urlShortenerService = urlShortenerService;
        this.clickRecorder = clickRecorder;
    }

    @GetMapping("/{shortCode}")
    public RedirectView redirect(@PathVariable String shortCode, HttpServletRequest request) {
        String longUrl = urlShortenerService.resolve(shortCode);
        clickRecorder.record(shortCode, request.getHeader("Referer"),
                request.getHeader("User-Agent"));
        RedirectView redirect = new RedirectView(longUrl, true, false);
        redirect.setStatusCode(HttpStatus.MOVED_PERMANENTLY);
        return redirect;
    }
}
