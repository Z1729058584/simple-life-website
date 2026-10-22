package com.example.memoryassistant.service;

import com.example.memoryassistant.config.AppProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DeepSeekClientTest {
    @Test void providerRequestHasBoundedOutputAndNeverReturnsProviderErrorBody() throws Exception {
        ObjectMapper json = new ObjectMapper();
        AtomicReference<JsonNode> payload = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/chat/completions", exchange -> {
            payload.set(json.readTree(exchange.getRequestBody()));
            byte[] response = "{\"choices\":[{\"message\":{\"content\":\"ok\"}}]}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, response.length);
            try (var stream = exchange.getResponseBody()) { stream.write(response); }
        });
        server.start();
        try {
            AppProperties properties = new AppProperties();
            properties.setDeepseekApiKey("synthetic-test-only");
            properties.setDeepseekBaseUrl("http://127.0.0.1:" + server.getAddress().getPort());
            DeepSeekClient client = new DeepSeekClient(json, properties, org.mockito.Mockito.mock(ProviderAttemptBudget.class));
            assertEquals("ok", client.chat("deepseek-flash", List.of(Map.of("role", "user", "content", "fixture"))));
            assertEquals(512, payload.get().get("max_tokens").asInt());
            assertEquals("disabled", payload.get().get("thinking").get("type").asText());
            properties.setDeepseekMaxOutputTokens(Integer.MAX_VALUE);
            client.chat("deepseek-flash", List.of(Map.of("role", "user", "content", "fixture")));
            assertEquals(1024, payload.get().get("max_tokens").asInt());

            server.removeContext("/chat/completions");
            server.createContext("/chat/completions", exchange -> {
                byte[] response = "sensitive-provider-body".getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(401, response.length);
                try (var stream = exchange.getResponseBody()) { stream.write(response); }
            });
            RuntimeException error = assertThrows(RuntimeException.class, () ->
                client.chat("deepseek-flash", List.of(Map.of("role", "user", "content", "fixture"))));
            assertFalse(error.getMessage().contains("sensitive-provider-body"));
            assertFalse(error.getMessage().contains("synthetic-test-only"));
        } finally { server.stop(0); }
    }
}
