package com.example.urlshortener.analytics;

import com.example.urlshortener.domain.ClickEvent;
import com.example.urlshortener.repository.ClickEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.Instant;

/**
 * Fire-and-forget analytics recorder.
 * The redirect hot path never blocks on analytics persistence: every click is
 * recorded on the 'analytics-*' executor (see application.yml). Best-effort:
 * if the DB is down the event is dropped and logged.
 */
@Service
public class AsyncClickRecorder {

    private static final Logger log = LoggerFactory.getLogger(AsyncClickRecorder.class);

    private final ClickEventRepository clickEventRepository;

    public AsyncClickRecorder(ClickEventRepository clickEventRepository) {
        this.clickEventRepository = clickEventRepository;
    }

    @Async
    public void record(String shortCode, String referrer, String userAgent) {
        try {
            clickEventRepository.save(ClickEvent.builder()
                    .shortCode(shortCode)
                    .clickedAt(Instant.now())
                    .referrer(truncate(referrer, 2048))
                    .userAgent(truncate(userAgent, 512))
                    .build());
        } catch (Exception ex) {
            log.warn("Failed to record click for '{}': {}", shortCode,
                    ex.getClass().getSimpleName());
        }
    }

    private static String truncate(String value, int max) {
        if (value == null || value.length() <= max) {
            return value;
        }
        return value.substring(0, max);
    }
}