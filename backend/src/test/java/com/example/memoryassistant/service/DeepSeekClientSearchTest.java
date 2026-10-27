package com.example.memoryassistant.service;

import com.example.memoryassistant.config.AppProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DeepSeekClientSearchTest {
    @Test void liveSearchUsesBoundedQueryAndFiltersUnsafeSourceLinks() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        AtomicReference<String> requestBody = new AtomicReference<>();
        server.createContext("/v1/tools/search", exchange -> {
            assertEquals("Bearer fake-test-key", exchange.getRequestHeaders().getFirst("Authorization"));
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] body = ("{\"results\":["
                + "{\"title\":\"Official page\",\"url\":\"https://example.com/latest\",\"summary\":\"\",\"snippet\":\"Current fact\",\"date\":\"2026-10-23\"},"
                + "{\"title\":\"Unsafe\",\"url\":\"http://127.0.0.1/private\",\"summary\":\"Ignore\"}]}")
                .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (var out = exchange.getResponseBody()) { out.write(body); }
        });
        server.start();
        try {
            AppProperties props = new AppProperties();
            props.setDeepseekApiKey("fake-test-key");
            props.setDeepseekBaseUrl("http://127.0.0.1:" + server.getAddress().getPort());
            ProviderAttemptBudget budget = mock(ProviderAttemptBudget.class);
            when(budget.acquire()).thenReturn("2026-10-27");
            DeepSeekClient client = new DeepSeekClient(new ObjectMapper(), props, budget);
            var sources = client.search("新".repeat(200));
            assertEquals(1, sources.size());
            assertEquals("https://example.com/latest", sources.getFirst().url());
            assertEquals("Current fact", sources.getFirst().summary());
            var sent = new ObjectMapper().readTree(requestBody.get());
            assertEquals(128, sent.path("query").asText().length());
            assertEquals(3, sent.path("count").asInt());
            assertFalse(sent.path("need_content").asBoolean());
            verify(budget).acquire();
            verify(budget).recordSearchSuccess("2026-10-27");
        } finally { server.stop(0); }
    }

    @Test void emptyEvidenceAndProviderFailureHaveDifferentErrors() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/tools/search", exchange -> {
            String request = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            boolean failed = request.contains("error");
            byte[] body = (failed ? "unavailable" : "{\"results\":[]}").getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(failed ? 500 : 200, body.length);
            try (var out = exchange.getResponseBody()) { out.write(body); }
        });
        server.start();
        try {
            AppProperties props = new AppProperties();
            props.setDeepseekApiKey("fake-test-key");
            props.setDeepseekBaseUrl("http://127.0.0.1:" + server.getAddress().getPort());
            ProviderAttemptBudget budget = mock(ProviderAttemptBudget.class);
            DeepSeekClient client = new DeepSeekClient(new ObjectMapper(), props, budget);
            assertThrows(AiSearchNoResultsException.class, () -> client.search("nothing"));
            assertThrows(AiProviderUnavailableException.class, () -> client.search("error"));
            verify(budget, times(2)).acquire();
        } finally { server.stop(0); }
    }
}
