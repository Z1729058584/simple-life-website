package com.example.memoryassistant.service;

import com.example.memoryassistant.entity.SiteMetricEntity;
import com.example.memoryassistant.entity.SiteMetricStateEntity;
import com.example.memoryassistant.repository.*;
import jakarta.annotation.PostConstruct;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class SiteAnalyticsService {
    public static final ZoneId BEIJING = ZoneId.of("Asia/Shanghai");
    public static final Set<String> PAGES = Set.of("/", "/index.html", "/manual.html", "/claim.html", "/home.html", "/register.html");
    private final SiteMetricRepository metrics;
    private final SiteMetricStateRepository state;
    private final UserRepository users;
    private final TransactionTemplate tx;
    private final boolean enabled;
    private final byte[] secret;
    // Existing registration timestamps are local server times, without an offset.
    private final ZoneId registrationZone = ZoneId.systemDefault();

    public SiteAnalyticsService(SiteMetricRepository metrics, SiteMetricStateRepository state, UserRepository users,
        PlatformTransactionManager manager, @Value("${app.analytics.enabled:false}") boolean enabled,
        @Value("${app.jwt-secret}") String secret) {
        this.metrics = metrics; this.state = state; this.users = users;
        this.tx = new TransactionTemplate(manager); this.enabled = enabled;
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
    }
    @PostConstruct void initialize() {
        if (enabled) tx.executeWithoutResult(s -> {
            if (!state.existsById("collection")) {
                var row = new SiteMetricStateEntity(); row.setId("collection"); row.setEnabledAt(Instant.now()); state.saveAndFlush(row);
            }
        });
    }
    public boolean enabled() { return enabled; }
    public synchronized void pageview(String eventId, String visitorId, String path) {
        if (!enabled || !PAGES.contains(path)) return;
        recordSafely(() -> insert("pv:" + eventId, "PAGEVIEW", null, fingerprint(today() + ":" + visitorId)));
    }
    public synchronized void download(String outcome, String channel, String ticketFingerprint) {
        if (!enabled) return;
        recordSafely(() -> {
            insert(UUID.randomUUID().toString(), "DOWNLOAD_REQUEST", channel, null);
            insert(UUID.randomUUID().toString(), outcome, channel, null);
            if ("DOWNLOAD_FULL".equals(outcome) && ticketFingerprint != null)
                insert("done:" + ticketFingerprint, "DOWNLOAD_UNIQUE", channel, null);
        });
    }
    private void insert(String id, String kind, String channel, String visitor) {
        if (metrics.existsById(id)) return;
        var row = new SiteMetricEntity(); row.setId(id); row.setDay(today()); row.setKind(kind);
        row.setChannel(channel); row.setVisitor(visitor); metrics.saveAndFlush(row);
    }
    private void recordSafely(Runnable action) {
        try { tx.executeWithoutResult(s -> action.run()); }
        catch (RuntimeException ex) { LoggerFactory.getLogger(getClass()).warn("Site metrics write failed; statistics may be incomplete"); }
    }
    public String fingerprint(String text) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256"); mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(text.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.GeneralSecurityException ex) { throw new IllegalStateException("Metrics fingerprint unavailable", ex); }
    }
    @Scheduled(cron = "0 20 3 * * *", zone = "Asia/Shanghai")
    public synchronized void prune() {
        if (enabled) recordSafely(() -> metrics.deleteByDayBefore(today().minusDays(89)));
    }
    public static LocalDate today() { return LocalDate.now(BEIJING); }
    public record DateRange(LocalDate start, LocalDate end) {}
    public DateRange range(LocalDate start, LocalDate end) {
        LocalDate last = end == null ? today() : end;
        LocalDate first = start == null ? last.minusDays(29) : start;
        if (last.isAfter(today()) || first.isAfter(last) || first.isBefore(today().minusDays(89)))
            throw new IllegalArgumentException("请选择最近90天内的有效日期范围（北京时间）");
        return new DateRange(first, last);
    }
    public static class Day {
        public LocalDate date;
        public long pv, approximateVisitors, registrations, downloadRequests, fullTransfers, completedDownloads, partialTransfers, failedTransfers;
        public long websiteDownloads, desktopDownloads;
        public Day(LocalDate date) { this.date = date; }
    }
    public record Summary(boolean collectionEnabled, Instant collectionStartedAt, String registrationTimeZone,
        long registeredCurrentTotal, long registrationsInRange, List<Day> days) {}
    public Summary summary(DateRange range) {
        Map<LocalDate, Day> days = new LinkedHashMap<>();
        range.start().datesUntil(range.end().plusDays(1)).forEach(d -> days.put(d, new Day(d)));
        for (var row : metrics.aggregate(range.start(), range.end())) {
            Day day = days.get(row.getDay());
            switch (row.getKind()) {
                case "PAGEVIEW" -> { day.pv += row.getTotal(); day.approximateVisitors += row.getVisitors(); }
                case "DOWNLOAD_REQUEST" -> day.downloadRequests += row.getTotal();
                case "DOWNLOAD_FULL" -> day.fullTransfers += row.getTotal();
                case "DOWNLOAD_PARTIAL" -> day.partialTransfers += row.getTotal();
                case "DOWNLOAD_FAILED" -> day.failedTransfers += row.getTotal();
                case "DOWNLOAD_UNIQUE" -> {
                    day.completedDownloads += row.getTotal();
                    if ("website".equals(row.getChannel())) day.websiteDownloads += row.getTotal();
                    if ("desktop".equals(row.getChannel())) day.desktopDownloads += row.getTotal();
                }
                default -> { }
            }
        }
        for (var registration : users.registrationDates(boundary(range.start()), boundary(range.end().plusDays(1)))) {
            LocalDate day = registration.getCreatedAt().atZone(registrationZone).withZoneSameInstant(BEIJING).toLocalDate();
            if (days.containsKey(day)) days.get(day).registrations++;
        }
        return new Summary(enabled, state.findById("collection").map(SiteMetricStateEntity::getEnabledAt).orElse(null),
            registrationZone.getId(), users.count(), days.values().stream().mapToLong(d -> d.registrations).sum(), List.copyOf(days.values()));
    }
    public record RegisteredUser(String maskedEmail, String registeredAt) {}
    public record UserPage(List<RegisteredUser> items, int page, int size, long total, int totalPages) {}
    public UserPage registeredUsers(int page, int size) {
        if (page < 0 || page > 10000 || size < 1 || size > 50) throw new IllegalArgumentException("分页参数无效，每页最多50条");
        var result = users.registrations(PageRequest.of(page, size, Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))));
        return new UserPage(result.stream().map(u -> new RegisteredUser(mask(u.getEmail()),
            u.getCreatedAt().atZone(registrationZone).toOffsetDateTime().toString())).toList(), page, size, result.getTotalElements(), result.getTotalPages());
    }
    private LocalDateTime boundary(LocalDate date) { return date.atStartOfDay(BEIJING).withZoneSameInstant(registrationZone).toLocalDateTime(); }
    private String mask(String email) { int at = email.lastIndexOf('@'); return at <= 0 ? "***" : email.substring(0, 1) + "***" + email.substring(at); }
}
