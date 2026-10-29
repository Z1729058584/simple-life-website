package com.example.memoryassistant.controller;

import com.example.memoryassistant.entity.SkinEntitlementEntity;
import com.example.memoryassistant.repository.SkinEntitlementRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "server.address=127.0.0.1",
    "app.commerce.enabled=false",
    "app.deepseek-api-key=",
    "app.alipay.merchant-private-key=",
    "app.alipay.public-key=",
    "app.memory-screening.blocked-terms=合成限制词",
    "spring.jpa.hibernate.ddl-auto=create-drop"
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class DesktopContractHttpTest {
    private static final Path TEMP_DIR;
    private static final Path PACKAGE;
    private static final Path WEBSITE_PACKAGE;
    private static final String EXPECTED_SHA256;
    private static final String WEBSITE_SHA256;
    private static final long EXPECTED_BYTES;
    private static final String VERSION = System.getProperty("joint.version", "2.18.1");

    static {
        try {
            TEMP_DIR = Files.createTempDirectory("simple-life-desktop-http-");
            TEMP_DIR.toFile().deleteOnExit();
            TEMP_DIR.resolve("test.db").toFile().deleteOnExit();
            TEMP_DIR.resolve("test.db-wal").toFile().deleteOnExit();
            TEMP_DIR.resolve("test.db-shm").toFile().deleteOnExit();
            String externalPackage = System.getProperty("joint.package");
            if (externalPackage == null || externalPackage.isBlank()) {
                PACKAGE = TEMP_DIR.resolve("XiaoQiangPet-Setup-" + VERSION + ".exe");
                PACKAGE.toFile().deleteOnExit();
                Files.write(PACKAGE, new byte[] {'M', 'Z', 1, 2, 3, 4});
                EXPECTED_BYTES = 6;
                EXPECTED_SHA256 = sha256(PACKAGE);
            } else {
                PACKAGE = Path.of(externalPackage).toAbsolutePath();
                EXPECTED_BYTES = Long.parseLong(System.getProperty("joint.bytes"));
                EXPECTED_SHA256 = System.getProperty("joint.sha256");
                if (EXPECTED_SHA256 == null || !EXPECTED_SHA256.matches("[0-9a-f]{64}")) {
                    throw new IllegalArgumentException("joint.sha256 must be the expected release SHA-256");
                }
            }
            WEBSITE_PACKAGE = TEMP_DIR.resolve("XiaoQiangPet-Setup-" + VERSION + ".zip");
            WEBSITE_PACKAGE.toFile().deleteOnExit();
            Files.write(WEBSITE_PACKAGE, new byte[] {'P', 'K', 3, 4, 5});
            WEBSITE_SHA256 = sha256(WEBSITE_PACKAGE);
        } catch (Exception ex) {
            throw new ExceptionInInitializerError(ex);
        }
    }

    @DynamicPropertySource
    static void testProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:sqlite:" + TEMP_DIR.resolve("test.db"));
        registry.add("app.jwt-secret", () -> "desktop-contract-" + TEMP_DIR.getFileName());
        registry.add("app.pet-download-file", () -> PACKAGE.toString());
        registry.add("app.pet-website-download-file", () -> WEBSITE_PACKAGE.toString());
        registry.add("app.pet-release-version", () -> VERSION);
        registry.add("app.pet-release-sha256", () -> EXPECTED_SHA256);
        registry.add("app.pet-website-release-sha256", () -> WEBSITE_SHA256);
        registry.add("app.pet-release-notes", () -> "Desktop contract test");
    }

    @LocalServerPort private int port;
    @Autowired private ObjectMapper json;
    @Autowired private SkinEntitlementRepository entitlements;
    private final HttpClient http = HttpClient.newHttpClient();

    @Test
    void pairedDesktopWritesScreenNewAndEditedMemoriesWithoutChangingStoredDataOnRejection() throws Exception {
        Account owner = register(); claim(owner);
        Device desktop = pair(owner, List.of("pet-home"));
        Map<String,Object> entry = Map.of("id","one","title","普通标题","text","普通日常","photo","","shared",false);
        Map<String,Object> home = Map.of("name","小强","personality","","likes","","published",false,"entries",List.of(entry));
        body(request("PUT","/api/desktop/pet-home",null,desktop.token(),Map.of("home",home)));
        // SQLite stores timestamps at millisecond precision; compare persisted reads, not the pre-flush response.
        JsonNode before = body(request("GET","/api/desktop/pet-home",null,desktop.token(),null));
        for (String id : List.of("one","new-entry")) {
            for (String field : List.of("title","text")) {
                var blockedEntry = new java.util.HashMap<String,Object>(entry);
                blockedEntry.put("id",id); blockedEntry.put(field,"合 成\u200b限制词");
                var blockedHome = new java.util.HashMap<String,Object>(home);
                blockedHome.put("entries",List.of(blockedEntry));
                var result = request("PUT","/api/desktop/pet-home",null,desktop.token(),
                    Map.of("version",before.get("version").asLong(),"home",blockedHome));
                assertEquals(400,result.statusCode(),result.body());
                assertEquals(before,body(request("GET","/api/pet-home",owner.jwt(),null,null)));
                assertEquals(before,body(request("GET","/api/desktop/pet-home",null,desktop.token(),null)));
            }
        }
        assertEquals(403,request("GET","/api/public/pet-homes/"+before.get("publicId").asText(),null,null,null).statusCode());
    }

    @Test
    void websiteNameIsReadableByAnyPairedDeviceButCannotBeChangedByDesktop() throws Exception {
        Account owner = register();
        claim(owner);
        Device basic = pair(owner, List.of("game-save"));
        JsonNode initial = body(request("GET", "/api/desktop/profile", null, basic.token(), null));
        assertEquals(2, initial.size());
        assertEquals("小强", initial.get("name").asText());
        assertTrue(initial.get("version").isNull());
        assertEquals(403, request("GET", "/api/desktop/pet-home", null, basic.token(), null).statusCode());
        assertEquals(403, request("GET", "/api/desktop/release", null, basic.token(), null).statusCode());
        assertEquals(403, request("POST", "/api/desktop/release-ticket", null, basic.token(), null).statusCode());
        String name = "橘".repeat(40);
        JsonNode saved = body(request("PUT", "/api/pet-home", owner.jwt(), null, homeUpdate(null, "  " + name + "  ")));
        long version = saved.get("version").asLong();
        assertEquals(name, saved.get("home").get("name").asText());
        JsonNode profile = body(request("GET", "/api/desktop/profile", null, basic.token(), null));
        assertEquals(name, profile.get("name").asText());
        assertEquals(version, profile.get("version").asLong());
        assertFalse(profile.has("email")); assertFalse(profile.has("home"));

        Device home = pair(owner, List.of("pet-home"));
        assertEquals(403, request("PUT", "/api/desktop/pet-home", null, home.token(), homeUpdate(version, "改名"))
            .statusCode());
        assertEquals(400, request("PUT", "/api/desktop/pet-home", null, home.token(), homeUpdate(null, "改名"))
            .statusCode());
        body(request("PUT", "/api/desktop/pet-home", null, home.token(), homeUpdate(version, name)));
        assertEquals(400, request("PUT", "/api/pet-home", owner.jwt(), null, homeUpdate(version + 1, "bad\nname"))
            .statusCode());
        assertEquals(400, request("PUT", "/api/pet-home", owner.jwt(), null, homeUpdate(version + 1, "橘".repeat(41)))
            .statusCode());

        Account fresh = register(); claim(fresh);
        Device freshDevice = pair(fresh, List.of("pet-home"));
        assertEquals(403, request("PUT", "/api/desktop/pet-home", null, freshDevice.token(), homeUpdate(null, "首次改名"))
            .statusCode());
        body(request("PUT", "/api/desktop/pet-home", null, freshDevice.token(), homeUpdate(null, "小强")));
        assertEquals(204, request("DELETE", "/api/pets/devices/" + basic.id(), owner.jwt(), null, null).statusCode());
        assertEquals(403, request("GET", "/api/desktop/profile", null, basic.token(), null).statusCode());
        assertEquals(403, request("GET", "/api/desktop/profile", null, null, null).statusCode());
    }

    @Test
    void memoriesStayPrivateAndPublicSharingIsClosed() throws Exception {
        Account owner = register();
        Account other = register();
        Map<String, Object> privateEntry = Map.of("id", "private-entry", "title", "private title",
            "text", "private memory", "photo", "rain", "shared", false);
        Map<String, Object> anotherEntry = Map.of("id", "another-entry", "title", "another title",
            "text", "another memory", "photo", "window", "shared", false);
        Map<String, Object> home = Map.of("name", "owner pet", "personality", "quiet", "likes", "sun",
            "published", false, "entries", List.of(privateEntry, anotherEntry));
        JsonNode saved = body(request("PUT", "/api/pet-home", owner.jwt(), null,
            Map.of("home", home)));
        String publicId = saved.get("publicId").asText();

        assertEquals(401, request("GET", "/api/pet-home", null, null, null).statusCode());
        assertEquals(0, body(request("GET", "/api/pet-home", other.jwt(), null, null))
            .get("home").get("entries").size());
        assertEquals(403, request("GET", "/api/public/pet-homes/" + publicId,
            null, null, null).statusCode());

        assertEquals(400, request("PUT", "/api/pet-home", owner.jwt(), null,
            Map.of("version", saved.get("version").asLong(), "home", Map.of(
                "name", "owner pet", "personality", "quiet", "likes", "sun",
                "published", true, "entries", List.of(privateEntry, anotherEntry)))).statusCode());
        Map<String, Object> sharedEntry = Map.of("id", "shared-entry", "title", "shared title",
            "text", "shared memory", "photo", "window", "shared", true);
        assertEquals(400, request("PUT", "/api/pet-home", owner.jwt(), null,
            Map.of("version", saved.get("version").asLong(), "home", Map.of(
                "name", "owner pet", "personality", "quiet", "likes", "sun",
                "published", false, "entries", List.of(privateEntry, sharedEntry)))).statusCode());
        assertEquals(2, body(request("GET", "/api/pet-home", owner.jwt(), null, null))
            .get("home").get("entries").size());
        assertFalse(body(request("GET", "/api/pet-home", owner.jwt(), null, null))
            .get("home").get("published").asBoolean());
        assertEquals(403, request("GET", "/api/public/pet-homes/" + publicId,
            null, null, null).statusCode());
    }

    private Map<String, Object> homeUpdate(Long version, String name) {
        Map<String, Object> update = new java.util.HashMap<>();
        update.put("version", version);
        update.put("home", Map.of("name", name, "personality", "quiet", "likes", "sun", "published", false, "entries", List.of()));
        return update;
    }

    @Test
    void entitlementFollowsThePaidAccountScopeAndRevocation() throws Exception {
        Account owner = register();
        assertEquals(403, request("POST", "/api/pets/device-pairing", owner.jwt(), null,
            Map.of("scopes", List.of("entitlements"))).statusCode());
        claim(owner);
        Device device = pair(owner, List.of("entitlements"));
        assertFalse(body(request("GET", "/api/desktop/entitlements", null, device.token(), null))
            .get("orangeLonghairOwned").asBoolean());
        assertEquals(VERSION, body(request("GET", "/api/desktop/release", null, device.token(), null))
            .get("version").asText());
        assertTrue(body(request("POST", "/api/desktop/release-ticket", null, device.token(), null))
            .get("url").asText().startsWith("/api/pets/download?ticket="));

        SkinEntitlementEntity entitlement = new SkinEntitlementEntity();
        entitlement.setUserId(owner.id());
        entitlement.setOrderId(UUID.randomUUID().toString());
        entitlement.setGrantedAt(LocalDateTime.now());
        entitlements.saveAndFlush(entitlement);
        assertTrue(body(request("GET", "/api/desktop/entitlements", null, device.token(), null))
            .get("orangeLonghairOwned").asBoolean());

        Account other = register();
        claim(other);
        Device otherDevice = pair(other, List.of("entitlements"));
        assertFalse(body(request("GET", "/api/desktop/entitlements", null, otherDevice.token(), null))
            .get("orangeLonghairOwned").asBoolean());
        assertEquals(403, request("DELETE", "/api/pets/devices/" + device.id(), other.jwt(), null, null)
            .statusCode());

        entitlements.deleteById(owner.id());
        assertFalse(body(request("GET", "/api/desktop/entitlements", null, device.token(), null))
            .get("orangeLonghairOwned").asBoolean());
        assertEquals(204, request("DELETE", "/api/pets/devices/" + device.id(), owner.jwt(), null, null)
            .statusCode());
        assertEquals(403, request("GET", "/api/desktop/entitlements", null, device.token(), null)
            .statusCode());
        assertEquals(403, request("GET", "/api/desktop/release", null, device.token(), null).statusCode());
        assertEquals(403, request("POST", "/api/desktop/release-ticket", null, device.token(), null)
            .statusCode());
    }

    @Test
    void updaterTicketStreamsTheExactConfiguredPackage() throws Exception {
        Account owner = register();
        claim(owner);
        Device device = pair(owner, List.of("updates"));
        assertEquals(403, request("GET", "/api/desktop/entitlements", null, device.token(), null)
            .statusCode());
        assertEquals(403, request("GET", "/api/desktop/release", null, null, null).statusCode());

        JsonNode release = body(request("GET", "/api/desktop/release", null, device.token(), null));
        assertEquals(VERSION, release.get("version").asText());
        assertEquals(PACKAGE.getFileName().toString(), release.get("fileName").asText());
        assertEquals(EXPECTED_BYTES, release.get("bytes").asLong());
        assertEquals(EXPECTED_SHA256, release.get("sha256").asText());

        String url = body(request("POST", "/api/desktop/release-ticket", null, device.token(), null))
            .get("url").asText();
        assertTrue(url.startsWith("/api/pets/download?ticket="));
        HttpResponse<InputStream> download = http.send(HttpRequest.newBuilder(uri(url)).GET().build(),
            HttpResponse.BodyHandlers.ofInputStream());
        assertEquals(200, download.statusCode());
        assertEquals(EXPECTED_BYTES, Long.parseLong(download.headers().firstValue("content-length").orElseThrow()));
        assertTrue(download.headers().firstValue("content-disposition").orElseThrow()
            .contains(PACKAGE.getFileName().toString()));
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        long count = 0;
        try (InputStream stream = download.body()) {
            byte[] buffer = new byte[64 * 1024];
            for (int read; (read = stream.read(buffer)) >= 0;) {
                digest.update(buffer, 0, read);
                count += read;
            }
        }
        assertEquals(EXPECTED_BYTES, count);
        assertEquals(EXPECTED_SHA256, HexFormat.of().formatHex(digest.digest()));
        assertEquals(403, request("GET", url + "changed", null, null, null).statusCode());
        assertEquals(204, request("DELETE", "/api/pets/devices/" + device.id(), owner.jwt(), null, null)
            .statusCode());
        assertEquals(403, request("GET", "/api/desktop/release", null, device.token(), null).statusCode());
        assertEquals(403, request("POST", "/api/desktop/release-ticket", null, device.token(), null)
            .statusCode());
    }

    @Test
    void websiteTicketStreamsZipWhileUpdaterKeepsExe() throws Exception {
        Account owner = register();
        claim(owner);
        String url = body(request("POST", "/api/pets/download-ticket", owner.jwt(), null, null))
            .get("url").asText();
        HttpResponse<byte[]> response = http.send(HttpRequest.newBuilder(uri(url)).GET().build(),
            HttpResponse.BodyHandlers.ofByteArray());
        assertEquals(200, response.statusCode());
        assertEquals("application/zip", response.headers().firstValue("content-type").orElseThrow());
        assertTrue(response.headers().firstValue("content-disposition").orElseThrow()
            .contains(WEBSITE_PACKAGE.getFileName().toString()));
        assertEquals(WEBSITE_SHA256, HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
            .digest(response.body())));
        assertEquals(403, request("GET", url + "changed", null, null, null).statusCode());
    }

    private Account register() throws Exception {
        String email = "desktop-" + UUID.randomUUID() + "@example.test";
        String password = "test-password-123";
        HttpResponse<String> response = request("POST", "/api/auth/register", null, null,
            Map.of("email", email, "password", password));
        assertEquals(200, response.statusCode());
        String userId = body(response).get("user").get("id").asText();
        JsonNode login = body(request("POST", "/api/auth/login", null, null,
            Map.of("email", email, "password", password)));
        assertEquals(userId, login.get("user").get("id").asText());
        return new Account(login.get("token").asText(), userId);
    }

    private void claim(Account account) throws Exception {
        assertTrue(body(request("POST", "/api/pets/claim", account.jwt(), null, null))
            .get("claimed").asBoolean());
    }

    private Device pair(Account account, List<String> scopes) throws Exception {
        String code = body(request("POST", "/api/pets/device-pairing", account.jwt(), null,
            Map.of("scopes", scopes))).get("code").asText();
        JsonNode result = body(request("POST", "/api/desktop/pair", null, null,
            Map.of("code", code, "deviceName", "HTTP contract test")));
        assertEquals(403, request("POST", "/api/desktop/pair", null, null,
            Map.of("code", code, "deviceName", "replay")).statusCode());
        return new Device(result.get("token").asText(), result.get("deviceId").asText());
    }

    private JsonNode body(HttpResponse<String> response) throws Exception {
        assertEquals(200, response.statusCode());
        return json.readTree(response.body());
    }

    private HttpResponse<String> request(String method, String path, String jwt, String deviceToken,
                                         Object payload) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri(path));
        if (jwt != null) builder.header("Authorization", "Bearer " + jwt);
        if (deviceToken != null) builder.header("X-Pet-Device-Token", deviceToken);
        if (payload != null) builder.header("Content-Type", "application/json");
        builder.method(method, payload == null ? HttpRequest.BodyPublishers.noBody()
            : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload), StandardCharsets.UTF_8));
        return http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(String path) {
        return URI.create("http://127.0.0.1:" + port + path);
    }

    private static String sha256(Path file) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)));
    }

    private record Account(String jwt, String id) {}
    private record Device(String token, String id) {}
}
