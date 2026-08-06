package com.example.urlshortener.api;

import com.example.urlshortener.analytics.ClickStatsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Analytics read endpoints.
 */
@RestController
@RequestMapping("/api/v1")
public class StatsController {

    private final ClickStatsService clickStatsService;

    public StatsController(ClickStatsService clickStatsService) {
        this.clickStatsService = clickStatsService;
    }

    @GetMapping("/stats/{shortCode}")
    public StatsResponse stats(@PathVariable String shortCode) {
        return new StatsResponse(shortCode, clickStatsService.totalClicks(shortCode));
    }

    public record StatsResponse(String shortCode, long totalClicks) {
    }
}