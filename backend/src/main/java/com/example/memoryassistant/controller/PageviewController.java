package com.example.memoryassistant.controller;

import com.example.memoryassistant.service.SiteAnalyticsService;
import com.example.memoryassistant.service.AiCreditService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import java.util.Locale;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
public class PageviewController {
    public record Pageview(@Pattern(regexp = "[a-fA-F0-9-]{36}") String eventId,
        @Pattern(regexp = "[a-fA-F0-9-]{36}") String visitorId,
        @Pattern(regexp = "/|/index\\.html|/manual\\.html|/claim\\.html|/home\\.html|/register\\.html") String path) {}
    private final SiteAnalyticsService analytics;
    public PageviewController(SiteAnalyticsService analytics) { this.analytics = analytics; }
    @PostMapping(value = "/api/analytics/pageview", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> record(@Valid @RequestBody Pageview pageview, HttpServletRequest request) {
        if (pageview.eventId() == null || pageview.visitorId() == null || pageview.path() == null)
            throw new IllegalArgumentException("访问事件字段不完整");
        // No IP, query string, referrer, account identifier or user-agent is stored.
        String agent = request.getHeader("User-Agent");
        if (agent == null || !agent.toLowerCase(Locale.ROOT).matches(".*(bot|spider|crawler|headless|curl|wget).*"))
            analytics.pageview(AiCreditService.canonicalRequestId(pageview.eventId()),
                AiCreditService.canonicalRequestId(pageview.visitorId()), pageview.path());
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }
}
