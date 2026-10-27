package com.example.memoryassistant.controller;

import com.example.memoryassistant.model.ChatRequest;
import com.example.memoryassistant.config.AppProperties;
import com.example.memoryassistant.repository.AiProviderBudgetRepository;
import com.example.memoryassistant.service.ProviderAttemptBudget;
import com.example.memoryassistant.service.AiCapacityException;
import com.example.memoryassistant.service.AiProviderUnavailableException;
import com.example.memoryassistant.service.MemoryService;
import com.example.memoryassistant.service.MemoryExtractor;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.concurrent.atomic.AtomicInteger;
import com.example.memoryassistant.model.ChatResponse;
import com.example.memoryassistant.repository.AiCreditWalletRepository;
import com.example.memoryassistant.repository.AiUsageRepository;
import com.example.memoryassistant.repository.PetDeviceRepository;
import com.example.memoryassistant.repository.PetClaimRepository;
import com.example.memoryassistant.service.AiCreditService;
import com.example.memoryassistant.service.AiRequestCoordinator;
import com.example.memoryassistant.service.AlipayGateway;
import com.example.memoryassistant.service.AssistantService;
import com.example.memoryassistant.service.CommerceService;
import com.example.memoryassistant.service.DeepSeekClient;
import com.example.memoryassistant.service.PlatformAiAccess;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "server.address=127.0.0.1", "spring.jpa.hibernate.ddl-auto=create-drop",
    "app.deepseek-api-key=", "app.commerce.allowed-email=*", "app.ai.reservation-timeout-minutes=15"
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class DesktopAiHttpTest {
    private static final Path TEMP_DIR;
    static {
        try {
            TEMP_DIR = Files.createTempDirectory("simple-life-ai-http-");
            TEMP_DIR.toFile().deleteOnExit();
            for (String file : List.of("test.db", "test.db-wal", "test.db-shm")) TEMP_DIR.resolve(file).toFile().deleteOnExit();
        } catch (Exception ex) { throw new ExceptionInInitializerError(ex); }
    }
    @DynamicPropertySource static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:sqlite:" + TEMP_DIR.resolve("test.db"));
        registry.add("app.jwt-secret", () -> "isolated-ai-http-" + TEMP_DIR.getFileName());
    }
    @LocalServerPort private int port;
    @Autowired private ObjectMapper json;
    @Autowired private AiCreditWalletRepository wallets;
    @Autowired private AiUsageRepository usages;
    @Autowired private AiCreditService credits;
    @Autowired private AiRequestCoordinator coordinator;
    @Autowired private AppProperties properties;
    @Autowired private ProviderAttemptBudget providerBudget;
    @Autowired private AiProviderBudgetRepository providerBudgets;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private PetDeviceRepository devices;
    @Autowired private PetClaimRepository claims;
    @MockitoBean private AssistantService assistant;
    @MockitoBean private DeepSeekClient deepSeek;
    @MockitoBean private PlatformAiAccess access;
    @MockitoBean private AlipayGateway alipay;
    private final HttpClient http = HttpClient.newHttpClient();

    @BeforeEach void stubs() {
        properties.setAiAccountMaxConcurrent(1);
        properties.setAiAccountRequestsPerMinute(60);
        properties.setAiDailyProviderAttempts(20);
        providerBudgets.deleteAll();
        when(deepSeek.isAvailable()).thenReturn(true);
        when(deepSeek.hasCapacity()).thenAnswer(call -> providerBudget.hasCapacity());
        when(deepSeek.defaultModel()).thenReturn("deepseek-flash");
        when(access.allowed(anyString())).thenReturn(true);
        when(alipay.ready()).thenReturn(true);
        when(alipay.appId()).thenReturn("fixture-app");
        when(alipay.sellerId()).thenReturn("fixture-seller");
        when(alipay.verify(anyMap())).thenReturn(true);
        when(alipay.paymentUrl(anyString(), anyString(), anyInt()))
            .thenReturn("https://openapi.alipaydev.com/gateway.do?fixture-only");
        when(assistant.chat(anyString(), any(ChatRequest.class), anyString())).thenAnswer(call -> {
            String message = ((ChatRequest) call.getArgument(1)).getMessage();
            if (message.equals("throw")) throw new IllegalStateException("fixture failure");
            return reply(message.equals("fallback") ? "fallback" : "ai");
        });
    }

    @Test void monthlyFreeTopUpIdempotencyAndFailureRefundWorkThroughHttp() throws Exception {
        Account account = register(); Device device = pair(account, "entitlements");
        body(request("POST", "/api/desktop/ai/authorize", null, device, Map.of("password", account.password()), null));
        Device otherScope = pair(account, "game-save");
        assertEquals(403, request("GET", "/api/desktop/ai/status", null, otherScope, null, null).statusCode());
        assertEquals(403, request("GET", "/api/desktop/ai/status", null, null, null, null).statusCode());
        JsonNode status = status(device);
        assertEquals(5, status.size()); assertEquals(20, status.get("monthlyFreeTotal").asInt());
        assertEquals(20, status.get("freeRemaining").asInt()); assertFalse(status.has("orders"));
        assertEquals(400, chat(device, "hello", null).statusCode());
        assertEquals(400, chat(device, "hello", "-".repeat(36)).statusCode());
        String first = UUID.randomUUID().toString();
        body(chat(device, "hello", first));
        body(chat(device, "hello", first));
        assertEquals(19, status(device).get("freeRemaining").asInt());
        for (int i = 1; i < 20; i++) body(chat(device, "hello", UUID.randomUUID().toString()));
        assertEquals(0, status(device).get("freeRemaining").asInt());
        assertEquals(402, chat(device, "hello", UUID.randomUUID().toString()).statusCode());

        JsonNode checkout = body(request("POST", "/api/commerce/orders", account, null,
            Map.of("productId", "ai-100"), null));
        String orderId = checkout.get("orderId").asText();
        assertEquals("success", notification(orderId).body());
        assertEquals("success", notification(orderId).body());
        assertEquals(100, status(device).get("paidCredits").asInt());
        body(chat(device, "hello", UUID.randomUUID().toString()));
        assertEquals(99, status(device).get("paidCredits").asInt());
        body(chat(device, "fallback", UUID.randomUUID().toString()));
        assertEquals(99, status(device).get("paidCredits").asInt());
        String failed = UUID.randomUUID().toString();
        assertEquals(500, chat(device, "throw", failed).statusCode());
        assertEquals(99, status(device).get("paidCredits").asInt());
        assertEquals(400, chat(device, "throw", failed).statusCode());
        assertEquals(99, status(device).get("paidCredits").asInt());
        verify(assistant, never()).chat(anyString(), any(), eq("deepseek-v4-pro"));
        verify(assistant, times(21)).chat(eq(account.id()), argThat(r -> r.getMessage().equals("hello")), eq("deepseek-flash"));
    }

    @Test void existingTwoFreeUsesAndNinetyFourPaidCreditsReceiveEighteenFreeCalls() throws Exception {
        Account account = register(); Device device = pair(account, "ai-chat");
        var wallet = CommerceService.newWallet(account.id());
        wallet.setFreeUsed(2); wallet.setPaidCredits(94); wallets.saveAndFlush(wallet);

        JsonNode before = status(device);
        assertEquals(20, before.get("monthlyFreeTotal").asInt());
        assertEquals(18, before.get("freeRemaining").asInt());
        assertEquals(94, before.get("paidCredits").asInt());

        String requestId = UUID.randomUUID().toString();
        body(chat(device, "hello", requestId));
        body(chat(device, "hello", requestId));
        JsonNode after = status(device);
        assertEquals(17, after.get("freeRemaining").asInt());
        assertEquals(94, after.get("paidCredits").asInt());
        assertEquals(3, wallets.findById(account.id()).orElseThrow().getFreeUsed());
        verify(assistant, times(1)).chat(eq(account.id()), any(), anyString());
    }

    @Test void explicitPasswordAuthorizationOnlyAddsAiToTheCurrentDevice() throws Exception {
        Account owner = register(); Device basic = pair(owner, "entitlements");
        Account other = register();
        assertEquals(200, request("GET", "/api/desktop/ai/status", null, basic, null, null).statusCode());
        HttpResponse<String> wrong = request("POST", "/api/desktop/ai/authorize", null, basic,
            Map.of("password", "wrong-password"), null);
        assertEquals(401, wrong.statusCode()); assertFalse(wrong.body().contains("wrong-password"));
        assertEquals(401, request("POST", "/api/desktop/ai/authorize", null, basic,
            Map.of("password", other.password(), "userId", other.id(), "deviceId", basic.id()), null).statusCode());
        assertEquals("entitlements", devices.findById(basic.id()).orElseThrow().getScopes());
        body(request("GET", "/api/desktop/profile", null, basic, null, null));
        body(request("GET", "/api/desktop/entitlements", null, basic, null, null));

        HttpResponse<String> authorized = request("POST", "/api/desktop/ai/authorize", null, basic,
            Map.of("password", owner.password(), "userId", other.id()), null);
        JsonNode result = body(authorized);
        assertEquals(1, result.size()); assertTrue(result.get("authorized").asBoolean());
        assertTrue(authorized.headers().firstValue("cache-control").orElse("").contains("no-store"));
        assertEquals("ai-chat,entitlements", devices.findById(basic.id()).orElseThrow().getScopes());
        body(request("POST", "/api/desktop/ai/authorize", null, basic, Map.of("password", owner.password()), null));
        assertEquals(1, body(request("GET", "/api/pets/devices", owner, null, null, null)).size());
        assertEquals(0, body(request("GET", "/api/pets/devices", other, null, null, null)).size());
        assertTrue(status(basic).get("available").asBoolean());
        assertEquals(403, request("GET", "/api/desktop/pet-home", null, basic, null, null).statusCode());
        assertEquals(403, request("GET", "/api/desktop/release", null, basic, null, null).statusCode());
        assertEquals(403, request("GET", "/api/desktop/game-save", null, basic, null, null).statusCode());
        assertEquals(401, request("POST", "/api/desktop/ai/authorize", null, basic, Map.of("password", other.password()), null).statusCode());
        assertTrue(status(basic).get("available").asBoolean());
        assertEquals(400, request("POST", "/api/desktop/ai/authorize", null, basic, Map.of(), null).statusCode());
        assertEquals(400, request("POST", "/api/desktop/ai/authorize", null, basic, Map.of("password", "        "), null).statusCode());
        assertEquals(400, request("POST", "/api/desktop/ai/authorize", null, basic, Map.of("password", "x".repeat(73)), null).statusCode());
        assertEquals(400, request("POST", "/api/desktop/ai/authorize", null, basic, Map.of("password", "猫".repeat(25)), null).statusCode());
        assertEquals("ai-chat,entitlements", devices.findById(basic.id()).orElseThrow().getScopes());
        assertEquals(204, request("DELETE", "/api/pets/devices/" + basic.id(), owner, null, null, null).statusCode());
        assertEquals(403, request("POST", "/api/desktop/ai/authorize", null, basic, Map.of("password", owner.password()), null).statusCode());
        Device legacy = pair(other, "game-save");
        body(request("POST", "/api/desktop/ai/authorize", null, legacy, Map.of("password", other.password()), null));
        assertEquals("ai-chat,game-save", devices.findById(legacy.id()).orElseThrow().getScopes());
        assertEquals(403, request("GET", "/api/desktop/entitlements", null, legacy, null, null).statusCode());
    }

    @Test void explicitSendConsentActivatesAiOnTheExistingAccountDeviceWithoutAnotherPassword() throws Exception {
        Account owner = register(); Device basic = pair(owner, "entitlements");
        assertEquals(200, request("GET", "/api/desktop/ai/status", null, basic, null, null).statusCode());
        assertEquals(403, chat(basic, "hello", UUID.randomUUID().toString()).statusCode());
        assertEquals(400, request("POST", "/api/desktop/ai/activate", null, basic,
            Map.of("consent", false), null).statusCode());
        assertEquals(400, request("POST", "/api/desktop/ai/activate", null, basic,
            Map.of(), null).statusCode());
        assertEquals("entitlements", devices.findById(basic.id()).orElseThrow().getScopes());

        var activated = request("POST", "/api/desktop/ai/activate", null, basic,
            Map.of("consent", true), null);
        assertTrue(body(activated).get("authorized").asBoolean());
        assertTrue(activated.headers().firstValue("cache-control").orElse("").contains("no-store"));
        assertEquals("ai-chat,entitlements", devices.findById(basic.id()).orElseThrow().getScopes());
        assertEquals(200, request("POST", "/api/desktop/ai/activate", null, basic,
            Map.of("consent", true), null).statusCode());
        assertEquals(200, chat(basic, "hello", UUID.randomUUID().toString()).statusCode());

        Device unrelated = pair(owner, "game-save");
        assertEquals(403, request("GET", "/api/desktop/ai/status", null, unrelated, null, null).statusCode());
        assertEquals(403, request("POST", "/api/desktop/ai/activate", null, unrelated,
            Map.of("consent", true), null).statusCode());
        assertEquals("game-save", devices.findById(unrelated.id()).orElseThrow().getScopes());
        assertEquals(204, request("DELETE", "/api/pets/devices/" + basic.id(), owner, null, null, null).statusCode());
        assertEquals(403, request("POST", "/api/desktop/ai/activate", null, basic,
            Map.of("consent", true), null).statusCode());
    }

    @Test void authorizationRejectsRevokedUnpairedUnclaimedAndUnknownDevicesWithoutChangingBindings() throws Exception {
        Account owner = register(); Device basic = pair(owner, "entitlements");
        assertEquals(403, request("POST", "/api/desktop/ai/authorize", null, null, Map.of("password", owner.password()), null).statusCode());
        assertEquals(403, request("POST", "/api/desktop/ai/authorize", null, new Device("z".repeat(43), "unknown"),
            Map.of("password", owner.password()), null).statusCode());
        assertEquals(204, request("DELETE", "/api/pets/devices/" + basic.id(), owner, null, null, null).statusCode());
        assertEquals(403, request("POST", "/api/desktop/ai/authorize", null, basic, Map.of("password", owner.password()), null).statusCode());
        assertEquals("entitlements", devices.findById(basic.id()).orElseThrow().getScopes());

        Account incomplete = register(); Device unpaired = pair(incomplete, "entitlements");
        var row = devices.findById(unpaired.id()).orElseThrow(); row.setPairedAt(null); devices.saveAndFlush(row);
        assertEquals(403, request("POST", "/api/desktop/ai/authorize", null, unpaired, Map.of("password", incomplete.password()), null).statusCode());
        assertEquals("entitlements", devices.findById(unpaired.id()).orElseThrow().getScopes());
        Account noClaim = register(); Device unclaimed = pair(noClaim, "entitlements");
        claims.deleteById(noClaim.id());
        assertEquals(403, request("POST", "/api/desktop/ai/authorize", null, unclaimed, Map.of("password", noClaim.password()), null).statusCode());
        assertEquals("entitlements", devices.findById(unclaimed.id()).orElseThrow().getScopes());
    }

    @Test void staleScopeWriteCannotUndoACompletedRevocation() throws Exception {
        Account owner = register(); Device basic = pair(owner, "entitlements");
        Long staleVersion = devices.findById(basic.id()).orElseThrow().getVersion();
        assertEquals(204, request("DELETE", "/api/pets/devices/" + basic.id(), owner, null, null, null).statusCode());
        Integer changed = new org.springframework.transaction.support.TransactionTemplate(transactionManager)
            .execute(ignored -> devices.authorizeAi(basic.id(), staleVersion, "ai-chat,entitlements"));
        assertEquals(0, changed);
        var row = devices.findById(basic.id()).orElseThrow();
        assertNotNull(row.getRevokedAt()); assertEquals("entitlements", row.getScopes());
        assertEquals(403, request("GET", "/api/desktop/profile", null, basic, null, null).statusCode());
        assertEquals(403, request("POST", "/api/desktop/ai/authorize", null, basic, Map.of("password", owner.password()), null).statusCode());
    }

    @Test void platformUseGateCoversWebsiteDesktopStatusAndCheckout() throws Exception {
        Account account = register(); Device device = pair(account, "ai-chat");
        when(access.allowed(account.id())).thenReturn(false);
        assertFalse(status(device).get("available").asBoolean());
        assertFalse(status(device).get("paymentAvailable").asBoolean());
        assertEquals(403, chat(device, "hello", UUID.randomUUID().toString()).statusCode());
        assertEquals(403, request("POST", "/api/chat", account, null,
            Map.of("message", "hello"), UUID.randomUUID().toString()).statusCode());
        assertEquals(400, request("POST", "/api/commerce/orders", account, null,
            Map.of("productId", "ai-100"), null).statusCode());
        verify(assistant, never()).chat(anyString(), any(), any());
        when(deepSeek.isAvailable()).thenReturn(false);
        body(chat(device, "fallback", null));
        body(request("POST", "/api/chat", account, null, Map.of("message", "fallback"), null));
        assertFalse(wallets.existsById(account.id()));
    }

    @Test void concurrentCallsCannotSpendTheSameLastPaidCredit() throws Exception {
        Account account = register(); Device device = pair(account, "ai-chat");
        var wallet = CommerceService.newWallet(account.id());
        wallet.setFreeUsed(CommerceService.MONTHLY_FREE); wallet.setPaidCredits(1); wallets.saveAndFlush(wallet);
        var calls = IntStream.range(0, 8).mapToObj(ignored -> CompletableFuture.supplyAsync(() -> {
            try { return chat(device, "hello", UUID.randomUUID().toString()).statusCode(); }
            catch (Exception ex) { throw new RuntimeException(ex); }
        })).toList();
        List<Integer> codes = calls.stream().map(CompletableFuture::join).toList();
        assertEquals(1, codes.stream().filter(code -> code == 200).count());
        assertEquals(7, codes.stream().filter(code -> code == 402 || code == 429).count());
        assertEquals(0, status(device).get("paidCredits").asInt());
    }

    @Test void abandonedReservationsRefundOnceButLiveRequestsAreNeverReclaimed() throws Exception {
        Account account = register(); Device device = pair(account, "ai-chat");
        String orphan = UUID.randomUUID().toString();
        credits.reserve(account.id(), orphan);
        assertEquals(0, coordinator.reclaimExpired());
        age(account, orphan);
        assertEquals(1, coordinator.reclaimExpired());
        assertEquals(0, coordinator.reclaimExpired());
        assertEquals(20, status(device).get("freeRemaining").asInt());
        assertEquals("EXPIRED", usages.findById(account.id() + ":" + orphan).orElseThrow().getStatus());

        var wallet = wallets.findById(account.id()).orElseThrow();
        wallet.setFreeUsed(CommerceService.MONTHLY_FREE); wallet.setPaidCredits(1); wallets.saveAndFlush(wallet);
        String paidOrphan = UUID.randomUUID().toString();
        credits.reserve(account.id(), paidOrphan); age(account, paidOrphan);
        assertEquals(1, coordinator.reclaimExpired());
        assertEquals(1, status(device).get("paidCredits").asInt());

        CountDownLatch entered = new CountDownLatch(1), release = new CountDownLatch(1);
        when(assistant.chat(eq(account.id()), argThat(r -> r.getMessage().equals("blocked")), anyString()))
            .thenAnswer(call -> { entered.countDown(); assertTrue(release.await(10, TimeUnit.SECONDS)); return reply("ai"); });
        String liveId = UUID.randomUUID().toString();
        CompletableFuture<HttpResponse<String>> live = CompletableFuture.supplyAsync(() -> {
            try { return chat(device, "blocked", liveId); } catch (Exception ex) { throw new RuntimeException(ex); }
        });
        try {
            assertTrue(entered.await(5, TimeUnit.SECONDS));
            age(account, liveId);
            assertEquals(0, coordinator.reclaimExpired());
            assertEquals(400, chat(device, "blocked", liveId).statusCode());
            assertEquals(429, chat(device, "hello", UUID.randomUUID().toString()).statusCode());
        } finally { release.countDown(); }
        assertEquals(200, live.get(10, TimeUnit.SECONDS).statusCode());
        assertEquals(0, status(device).get("paidCredits").asInt());
        body(chat(device, "blocked", liveId));
        assertEquals(0, status(device).get("paidCredits").asInt());
    }

    @Test void accountRateLimitDoesNotDebitOrBlockCompletedReplays() throws Exception {
        properties.setAiAccountRequestsPerMinute(2);
        Account account = register(); Device device = pair(account, "ai-chat");
        String first = UUID.randomUUID().toString();
        body(chat(device, "hello", first)); body(chat(device, "hello", first));
        body(chat(device, "hello", UUID.randomUUID().toString()));
        var wallet = wallets.findById(account.id()).orElseThrow(); wallet.setPaidCredits(100); wallets.saveAndFlush(wallet);
        String rejected = UUID.randomUUID().toString();
        assertEquals(429, chat(device, "hello", rejected).statusCode());
        assertFalse(usages.existsById(account.id() + ":" + rejected));
        assertEquals(100, status(device).get("paidCredits").asInt());
        body(chat(device, "hello", first));
    }

    @Test void failedLiveSearchReturnsServiceErrorAndRefundsTheReservedCredit() throws Exception {
        Account account = register(); Device device = pair(account, "ai-chat");
        when(assistant.chat(eq(account.id()), argThat(r -> r != null && r.isWebSearch()), anyString()))
            .thenThrow(new AiProviderUnavailableException("联网搜索暂不可用，本次不扣次数"));
        String requestId = UUID.randomUUID().toString();
        var response = request("POST", "/api/chat", account, null,
            Map.of("message", "今日天气", "webSearch", true), requestId);
        assertEquals(503, response.statusCode());
        assertEquals(20, status(device).get("freeRemaining").asInt());
        assertEquals("FAILED", usages.findById(account.id() + ":" + requestId).orElseThrow().getStatus());
    }

    @Test void exhaustedProviderBudgetRefundsTheUserAndReplayConsumesNoNewBudget() throws Exception {
        properties.setAiDailyProviderAttempts(1);
        when(assistant.chat(anyString(), argThat(r -> r != null && r.getMessage().equals("budget")), anyString()))
            .thenAnswer(call -> { providerBudget.acquire(); return reply("ai"); });
        Account account = register(); Device device = pair(account, "ai-chat");
        String first = UUID.randomUUID().toString();
        body(chat(device, "budget", first)); body(chat(device, "budget", first));
        assertEquals(1, providerAttempts());
        assertEquals(429, chat(device, "budget", UUID.randomUUID().toString()).statusCode());
        assertEquals(1, providerAttempts());
        assertEquals(19, status(device).get("freeRemaining").asInt());
        assertFalse(status(device).get("available").asBoolean());
        assertEquals(400, request("POST", "/api/commerce/orders", account, null,
            Map.of("productId", "ai-100"), null).statusCode());
        assertFalse(status(device).get("available").asBoolean());
        assertFalse(status(device).get("paymentAvailable").asBoolean());
    }

    @Test void providerTokenAndSearchUsagePersistWithoutChatText() throws Exception {
        String day = providerBudget.acquire();
        providerBudget.recordChatUsage(day, "deepseek-flash", json.readTree(
            "{\"prompt_tokens\":100,\"prompt_cache_hit_tokens\":25,\"completion_tokens\":30}"));
        providerBudget.recordChatUsage(day, "deepseek-v4-pro", json.readTree(
            "{\"prompt_tokens\":80,\"prompt_tokens_details\":{\"cached_tokens\":10},\"completion_tokens\":20}"));
        providerBudget.recordSearchSuccess(day);
        var usage = providerBudgets.findById(day).orElseThrow();
        assertEquals(1, usage.getAttempts());
        assertEquals(100, usage.getFlashPromptTokens());
        assertEquals(25, usage.getFlashCachedTokens());
        assertEquals(30, usage.getFlashCompletionTokens());
        assertEquals(80, usage.getProPromptTokens());
        assertEquals(10, usage.getProCachedTokens());
        assertEquals(20, usage.getProCompletionTokens());
        assertEquals(1, usage.getSuccessfulSearches());
    }

    @Test void failedProviderAttemptsRemainCountedAcrossAServiceRestart() throws Exception {
        properties.setAiDailyProviderAttempts(2);
        AtomicInteger hits = new AtomicInteger();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/chat/completions", exchange -> {
            hits.incrementAndGet(); exchange.getRequestBody().readAllBytes();
            byte[] response = "fixture failure".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(500, response.length);
            try (var stream = exchange.getResponseBody()) { stream.write(response); }
        });
        server.start();
        try {
            AppProperties clientProperties = new AppProperties();
            clientProperties.setDeepseekApiKey("synthetic-test-only");
            clientProperties.setDeepseekBaseUrl("http://127.0.0.1:" + server.getAddress().getPort());
            DeepSeekClient client = new DeepSeekClient(json, clientProperties, providerBudget);
            for (int attempt = 0; attempt < 2; attempt++) assertThrows(RuntimeException.class,
                () -> client.chat("deepseek-flash", List.of(Map.of("role", "user", "content", "fixture"))));
            ProviderAttemptBudget restarted = new ProviderAttemptBudget(providerBudgets, transactionManager, properties);
            assertThrows(AiCapacityException.class, restarted::acquire);
            assertThrows(AiCapacityException.class,
                () -> client.chat("deepseek-flash", List.of(Map.of("role", "user", "content", "fixture"))));
            assertEquals(2, hits.get()); assertEquals(2, providerAttempts());
        } finally { server.stop(0); }
    }

    @Test void concurrentGlobalProviderBudgetClaimsNeverExceedTheDailyLimit() {
        properties.setAiDailyProviderAttempts(3);
        var claims = IntStream.range(0, 8).mapToObj(ignored -> CompletableFuture.supplyAsync(() -> {
            try { providerBudget.acquire(); return true; } catch (AiCapacityException ex) { return false; }
        })).toList();
        assertEquals(3, claims.stream().map(CompletableFuture::join).filter(Boolean::booleanValue).count());
        assertEquals(3, providerAttempts());
    }

    @Test void optionalExtractionBudgetOrProviderFailureNeverDiscardsASuccessfulReply() throws Exception {
        for (int limit : List.of(1, 2)) {
            providerBudgets.deleteAll(); properties.setAiDailyProviderAttempts(limit);
            AtomicInteger hits = new AtomicInteger();
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/chat/completions", exchange -> {
                int hit = hits.incrementAndGet(); exchange.getRequestBody().readAllBytes();
                byte[] response = (hit == 1 ? "{\"choices\":[{\"message\":{\"content\":\"successful reply\"}}]}" : "fixture extraction failure")
                    .getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(hit == 1 ? 200 : 500, response.length);
                try (var stream = exchange.getResponseBody()) { stream.write(response); }
            });
            server.start();
            try {
                AppProperties clientProperties = new AppProperties();
                clientProperties.setDeepseekApiKey("synthetic-test-only");
                clientProperties.setDeepseekBaseUrl("http://127.0.0.1:" + server.getAddress().getPort());
                DeepSeekClient client = new DeepSeekClient(json, clientProperties, providerBudget);
                MemoryService memory = mock(MemoryService.class);
                when(memory.retrieveRelevantMemories(anyString(), anyString())).thenReturn(List.of());
                when(memory.recentTurns(anyString())).thenReturn(List.of());
                AssistantService realAssistant = new AssistantService(memory, new MemoryExtractor(client, json), client, clientProperties);
                when(assistant.chat(anyString(), any(ChatRequest.class), anyString())).thenAnswer(call ->
                    realAssistant.chat(call.getArgument(0), call.getArgument(1), call.getArgument(2)));
                Account account = register(); Device device = pair(account, "ai-chat");
                JsonNode response = body(chat(device, "fixture", UUID.randomUUID().toString()));
                assertEquals("ai", response.get("mode").asText());
                assertEquals("successful reply", response.get("reply").asText());
                assertEquals(19, status(device).get("freeRemaining").asInt());
                assertEquals(limit, providerAttempts()); assertEquals(limit, hits.get());
                assertEquals(429, chat(device, "fixture", UUID.randomUUID().toString()).statusCode());
                assertEquals(19, status(device).get("freeRemaining").asInt());
                assertEquals(limit, providerAttempts()); assertEquals(limit, hits.get());
            } finally { server.stop(0); }
        }
    }

    private int providerAttempts() { return providerBudgets.findAll().stream().mapToInt(row -> row.getAttempts()).sum(); }

    private void age(Account account, String requestId) {
        var usage = usages.findById(account.id() + ":" + requestId).orElseThrow();
        usage.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC).minusMinutes(30)); usages.saveAndFlush(usage);
    }
    private ChatResponse reply(String mode) { return new ChatResponse("fixture reply", List.of(), List.of(), mode, "deepseek", "deepseek-flash", null); }
    private JsonNode status(Device device) throws Exception { return body(request("GET", "/api/desktop/ai/status", null, device, null, null)); }
    private HttpResponse<String> chat(Device device, String message, String key) throws Exception {
        return request("POST", "/api/desktop/ai/chat", null, device, Map.of("message", message), key);
    }
    private Account register() throws Exception {
        String password = "test-" + UUID.randomUUID();
        JsonNode result = body(request("POST", "/api/auth/register", null, null,
            Map.of("email", "ai-" + UUID.randomUUID() + "@example.test", "password", password), null));
        Account account = new Account(result.get("token").asText(), result.get("user").get("id").asText(), password);
        body(request("POST", "/api/pets/claim", account, null, null, null)); return account;
    }
    private Device pair(Account account, String scope) throws Exception {
        String code = body(request("POST", "/api/pets/device-pairing", account, null, Map.of("scopes", List.of(scope)), null)).get("code").asText();
        JsonNode result = body(request("POST", "/api/desktop/pair", null, null, Map.of("code", code, "deviceName", "isolated AI test"), null));
        return new Device(result.get("token").asText(), result.get("deviceId").asText());
    }
    private JsonNode body(HttpResponse<String> response) throws Exception { assertEquals(200, response.statusCode()); return json.readTree(response.body()); }
    private HttpResponse<String> request(String method, String path, Account account, Device device, Object payload, String key) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
        if (account != null) builder.header("Authorization", "Bearer " + account.jwt());
        if (device != null) builder.header("X-Pet-Device-Token", device.token());
        if (key != null) builder.header("Idempotency-Key", key);
        if (path.endsWith("/chat")) builder.header("x-ai-model", "deepseek-v4-pro");
        if (payload != null) builder.header("Content-Type", "application/json");
        builder.method(method, payload == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload)));
        return http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }
    private HttpResponse<String> notification(String orderId) throws Exception {
        Map<String, String> params = Map.of("app_id", "fixture-app", "seller_id", "fixture-seller", "out_trade_no", orderId,
            "trade_no", "fixture-" + orderId, "total_amount", "10.00", "trade_status", "TRADE_SUCCESS");
        String form = params.entrySet().stream().map(e -> URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8) + "="
            + URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8)).collect(java.util.stream.Collectors.joining("&"));
        return http.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/commerce/alipay/notify"))
            .header("Content-Type", "application/x-www-form-urlencoded").POST(HttpRequest.BodyPublishers.ofString(form)).build(), HttpResponse.BodyHandlers.ofString());
    }
    private record Account(String jwt, String id, String password) {}
    private record Device(String token, String id) {}
}
