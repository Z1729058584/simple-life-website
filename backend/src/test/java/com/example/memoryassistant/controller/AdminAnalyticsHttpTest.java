package com.example.memoryassistant.controller;

import com.example.memoryassistant.entity.UserEntity;
import com.example.memoryassistant.repository.*;
import com.example.memoryassistant.service.PetClaimService;
import com.fasterxml.jackson.databind.*;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "server.address=127.0.0.1", "spring.jpa.hibernate.ddl-auto=create-drop", "app.analytics.enabled=true",
    "app.admin.user-ids=11111111-1111-4111-8111-111111111111", "app.deepseek-api-key="
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class AdminAnalyticsHttpTest {
    static final Path TEMP, EXE, ZIP;
    static final String ADMIN = "11111111-1111-4111-8111-111111111111";
    static final String PASSWORD = "isolated-test-password";
    static {
        try {
            TEMP = Files.createTempDirectory("site-admin-http-");
            EXE = TEMP.resolve("fixture.exe"); ZIP = TEMP.resolve("fixture.zip");
            Files.write(EXE, new byte[]{'M','Z',1,2,3,4}); Files.write(ZIP, new byte[]{'P','K',3,4,5});
            TEMP.toFile().deleteOnExit();
            for (String f : List.of("fixture.exe", "fixture.zip", "test.db", "test.db-wal", "test.db-shm")) TEMP.resolve(f).toFile().deleteOnExit();
        } catch (Exception e) { throw new ExceptionInInitializerError(e); }
    }
    @DynamicPropertySource static void config(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", () -> "jdbc:sqlite:" + TEMP.resolve("test.db"));
        r.add("app.jwt-secret", () -> "isolated-admin-" + TEMP.getFileName());
        r.add("app.pet-download-file", EXE::toString); r.add("app.pet-website-download-file", ZIP::toString);
        r.add("app.pet-release-version", () -> "2.19.12");
        r.add("app.pet-release-sha256", () -> sha(EXE)); r.add("app.pet-website-release-sha256", () -> sha(ZIP));
    }
    static String sha(Path path) { try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path))); } catch (Exception e) { throw new RuntimeException(e); } }
    @LocalServerPort int port;
    @Autowired ObjectMapper json;
    @Autowired UserRepository users;
    @Autowired SiteMetricRepository metrics;
    @Autowired SiteMetricStateRepository metricState;
    @Autowired org.springframework.transaction.PlatformTransactionManager transactionManager;
    @Autowired org.springframework.core.env.Environment environment;
    @Autowired PetClaimService claims;
    final HttpClient http = HttpClient.newHttpClient();
    String adminToken;
    @BeforeEach void setup() throws Exception {
        metrics.deleteAll();
        if (!users.existsById(ADMIN)) {
            var admin = new UserEntity(); admin.setId(ADMIN); admin.setEmail("z1729058584@gmail.com");
            admin.setPasswordHash(new BCryptPasswordEncoder().encode(PASSWORD)); users.saveAndFlush(admin);
        }
        adminToken = body(call("POST", "/api/auth/login", null, Map.of("email", "Z1729058584@GMAIL.COM", "password", PASSWORD), Map.of())).get("token").asText();
    }
    HttpResponse<String> call(String method, String path, String token, Object data, Map<String,String> headers) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).header("Content-Type", "application/json");
        if (token != null) builder.header("Authorization", "Bearer " + token);
        headers.forEach(builder::header);
        builder.method(method, data == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(data)));
        return http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }
    JsonNode body(HttpResponse<String> response) throws Exception { assertEquals(200, response.statusCode(), response.body()); return json.readTree(response.body()); }
    JsonNode summary() throws Exception { return body(call("GET", "/api/admin/analytics", adminToken, null, Map.of())); }
    long total(String key) throws Exception { long sum = 0; for (var d : summary().get("days")) sum += d.get(key).asLong(); return sum; }
    JsonNode register() throws Exception { return body(call("POST", "/api/auth/register", null,
        Map.of("email", "ordinary-" + UUID.randomUUID() + "@example.com", "password", PASSWORD, "admin", true, "role", "ADMIN"), Map.of())); }

    @Test void anonymousOrdinaryAndForgedRolesCannotReadAdminData() throws Exception {
        String ordinary = register().get("token").asText();
        for (String path : List.of("/api/admin/analytics", "/api/admin/users?page=0&size=1")) {
            assertEquals(401, call("GET", path, null, null, Map.of()).statusCode());
            assertEquals(403, call("GET", path, ordinary, null, Map.of("X-Admin", "true", "X-User-Id", ADMIN)).statusCode());
            assertEquals(401, call("GET", path, "invalid-token", null, Map.of()).statusCode());
        }
        assertTrue(summary().get("collectionEnabled").asBoolean());
        assertNotNull(summary().get("collectionStartedAt"));
    }
    @Test void eventsDeduplicateAndNeverStoreQueriesOrVisitorIdentifiers() throws Exception {
        String visitor = UUID.randomUUID().toString(), event = UUID.randomUUID().toString();
        var data = Map.of("eventId", event, "visitorId", visitor, "path", "/");
        for (int i = 0; i < 2; i++) assertEquals(204, call("POST", "/api/analytics/pageview", null, data, Map.of()).statusCode());
        assertEquals(204, call("POST", "/api/analytics/pageview", null,
            Map.of("eventId", UUID.randomUUID().toString(), "visitorId", visitor, "path", "/manual.html"), Map.of()).statusCode());
        assertEquals(2, total("pv")); assertEquals(1, total("approximateVisitors"));
        for (String path : List.of("/api/health", "/assets/a.png", "/?ticket=secret", "/admin.html"))
            assertEquals(400, call("POST", "/api/analytics/pageview", null,
                Map.of("eventId", UUID.randomUUID().toString(), "visitorId", visitor, "path", path), Map.of()).statusCode());
        assertEquals(204, call("POST", "/api/analytics/pageview", null,
            Map.of("eventId", UUID.randomUUID().toString(), "visitorId", visitor, "path", "/"), Map.of("User-Agent", "Baiduspider")).statusCode());
        assertEquals(2, total("pv"));
        assertTrue(metrics.findAll().stream().allMatch(row -> !visitor.equals(row.getVisitor()) && row.getVisitor().length() == 64));
    }
    @Test void completedTransfersAreNotTicketsAndZipExeAndRangesStaySeparate() throws Exception {
        var account = register(); String id = account.get("user").get("id").asText();
        claims.claim(id);
        String website = claims.ticket(id).url(), desktop = claims.desktopTicket(id).url();
        assertEquals(0, total("downloadRequests"));
        for (String url : List.of(website, website, desktop)) assertEquals(200, call("GET", url, null, null, Map.of()).statusCode());
        assertEquals(206, call("GET", desktop, null, null, Map.of("Range", "bytes=0-1")).statusCode());
        assertEquals(403, call("GET", "/api/pets/download?ticket=invalid-secret", null, null, Map.of()).statusCode());
        call("HEAD", desktop, null, null, Map.of());
        assertEquals(5, total("downloadRequests")); assertEquals(3, total("fullTransfers"));
        assertEquals(2, total("completedDownloads")); assertEquals(1, total("websiteDownloads")); assertEquals(1, total("desktopDownloads"));
        assertEquals(1, total("partialTransfers")); assertEquals(1, total("failedTransfers"));
        assertFalse(json.writeValueAsString(metrics.findAll()).contains("invalid-secret"));
    }
    @Test void usersArePagedMaskedAndContainOnlyMinimalFields() throws Exception {
        register(); register();
        var response = call("GET", "/api/admin/users?page=0&size=1", adminToken, null, Map.of());
        assertTrue(response.headers().firstValue("cache-control").orElse("").contains("no-store"));
        var data = body(response); assertEquals(1, data.get("items").size());
        var row = data.get("items").get(0); assertEquals(2, row.size()); assertTrue(row.get("maskedEmail").asText().contains("***@"));
        assertFalse(response.body().contains("password")); assertFalse(response.body().contains("token")); assertFalse(response.body().contains("gmail.com"));
        assertTrue(summary().get("registeredCurrentTotal").asInt() >= 3);
        assertTrue(summary().get("registrationsInRange").asInt() >= 3);
        assertEquals(400, call("GET", "/api/admin/users?size=51", adminToken, null, Map.of()).statusCode());
        assertEquals(400, call("GET", "/api/admin/users?page=-1", adminToken, null, Map.of()).statusCode());
    }
    @Test void datesAreBoundedAndOldPeriodContainsNoInventedTraffic() throws Exception {
        String yesterday = LocalDate.now(com.example.memoryassistant.service.SiteAnalyticsService.BEIJING).minusDays(1).toString();
        var data = body(call("GET", "/api/admin/analytics?start=" + yesterday + "&end=" + yesterday, adminToken, null, Map.of()));
        assertEquals(1, data.get("days").size()); assertEquals(0, data.get("days").get(0).get("pv").asInt());
        assertEquals(400, call("GET", "/api/admin/analytics?start=2000-01-01", adminToken, null, Map.of()).statusCode());
        assertEquals(400, call("GET", "/api/admin/analytics?start=not-a-date", adminToken, null, Map.of()).statusCode());
    }
    @Test void deduplicationSurvivesCollectorRecreationAndDisabledCollectionDoesNothing() throws Exception {
        String event = UUID.randomUUID().toString(), visitor = UUID.randomUUID().toString();
        var first = new com.example.memoryassistant.service.SiteAnalyticsService(metrics, metricState, users, transactionManager,
            true, environment.getProperty("app.jwt-secret"));
        first.pageview(event, visitor, "/");
        var restarted = new com.example.memoryassistant.service.SiteAnalyticsService(metrics, metricState, users, transactionManager,
            true, environment.getProperty("app.jwt-secret"));
        restarted.pageview(event, visitor, "/");
        assertEquals(1, total("pv"));
        assertNotEquals(first.fingerprint("2026-10-27:" + visitor), first.fingerprint("2026-10-28:" + visitor));
        var disabled = new com.example.memoryassistant.service.SiteAnalyticsService(metrics, metricState, users, transactionManager,
            false, environment.getProperty("app.jwt-secret"));
        disabled.pageview(UUID.randomUUID().toString(), visitor, "/");
        disabled.download("DOWNLOAD_FULL", "website", "not-a-real-ticket");
        assertEquals(1, total("pv")); assertEquals(0, total("downloadRequests"));
    }
    @Test void retentionRemovesOnlyOldMetricRows() {
        var old = new com.example.memoryassistant.entity.SiteMetricEntity();
        old.setId("expired-fixture"); old.setKind("PAGEVIEW");
        old.setDay(com.example.memoryassistant.service.SiteAnalyticsService.today().minusDays(90)); metrics.saveAndFlush(old);
        var collector = new com.example.memoryassistant.service.SiteAnalyticsService(metrics, metricState, users, transactionManager,
            true, environment.getProperty("app.jwt-secret"));
        collector.pageview(UUID.randomUUID().toString(), UUID.randomUUID().toString(), "/");
        long accounts = users.count(); collector.prune();
        assertFalse(metrics.existsById("expired-fixture")); assertEquals(1, metrics.count()); assertEquals(accounts, users.count());
    }
}
