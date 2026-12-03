package com.example.Blogging_Platform_V.controller.rest;

import org.springframework.security.access.prepost.PreAuthorize;
import static com.example.Blogging_Platform_V.controller.rest.ApiResponse.ok;

import com.example.Blogging_Platform_V.dto.TrendingPost;
import com.example.Blogging_Platform_V.service.AnalyticsService;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class AnalyticsController {
    private final AnalyticsService analytics;

    public AnalyticsController(AnalyticsService analytics) {
        this.analytics = analytics;
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/dashboard")
    public ApiResponse<Map<String, Long>> dashboard() {
        return ok("Dashboard calculated.", analytics.dashboard());
    }

    /** The most commented posts. */
    @PreAuthorize("hasAnyRole('ADMIN', 'AUTHOR', 'READER')")
    @GetMapping("/analytics/trending")
    public ApiResponse<List<TrendingPost>> trending(@RequestParam(defaultValue = "10") int limit) {
        return ok("Trending posts found.", analytics.trending(Math.max(1, Math.min(limit, 50))));
    }
}
