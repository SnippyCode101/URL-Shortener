package com.example.urlshortener.analytics;

import com.example.urlshortener.repository.ClickEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Read-side analytics queries for click statistics.
 */
@Service
public class ClickStatsService {

    private final ClickEventRepository clickEventRepository;

    public ClickStatsService(ClickEventRepository clickEventRepository) {
        this.clickEventRepository = clickEventRepository;
    }

    @Transactional(readOnly = true)
    public long totalClicks(String shortCode) {
        return clickEventRepository.countByShortCode(shortCode);
    }
}