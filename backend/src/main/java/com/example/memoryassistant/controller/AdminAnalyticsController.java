package com.example.memoryassistant.controller;

import com.example.memoryassistant.security.CurrentUser;
import com.example.memoryassistant.service.*;
import java.time.LocalDate;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/admin")
public class AdminAnalyticsController {
    private final AdminAccess access;
    private final SiteAnalyticsService analytics;
    public AdminAnalyticsController(AdminAccess access, SiteAnalyticsService analytics) { this.access = access; this.analytics = analytics; }
    @ExceptionHandler(org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class)
    public ResponseEntity<java.util.Map<String, String>> invalidParameter() {
        return ResponseEntity.badRequest().cacheControl(CacheControl.noStore()).body(java.util.Map.of("message", "日期或分页参数格式无效"));
    }
    @GetMapping("/analytics")
    public ResponseEntity<SiteAnalyticsService.Summary> summary(@RequestParam(required = false) LocalDate start,
        @RequestParam(required = false) LocalDate end) {
        access.require(CurrentUser.id());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(analytics.summary(analytics.range(start, end)));
    }
    @GetMapping("/users")
    public ResponseEntity<SiteAnalyticsService.UserPage> users(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        access.require(CurrentUser.id());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(analytics.registeredUsers(page, size));
    }
}
