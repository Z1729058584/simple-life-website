package com.example.memoryassistant.service;

import com.example.memoryassistant.config.AppProperties;
import com.example.memoryassistant.model.ModelOption;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class DeepSeekClient {

    private static final List<ModelOption> MODELS = List.of(
        new ModelOption("deepseek-flash", "DeepSeek Flash", false, "Fast DeepSeek model for daily chat and extraction."),
        new ModelOption("deepseek-v4-pro", "DeepSeek V4 Pro", false, "Stronger DeepSeek model for complex reasoning.")
    );

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final AppProperties appProperties;
    private final ProviderAttemptBudget budget;

    public DeepSeekClient(ObjectMapper objectMapper, AppProperties appProperties, ProviderAttemptBudget budget) {
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
        this.objectMapper = objectMapper;
        this.appProperties = appProperties;
        this.budget = budget;
    }

    public boolean isAvailable() {
        return !apiKey().isBlank();
    }

    public boolean hasCapacity() { return budget.hasCapacity(); }

    public List<ModelOption> listModels() {
        return MODELS;
    }

    public String defaultModel() {
        String configured = appProperties.getDeepseekModel();
        return configured == null || configured.isBlank() ? "deepseek-flash" : configured.trim();
    }

    public record SearchResult(String title, String url, String summary, String date) {}

    public List<SearchResult> search(String query) {
        if (apiKey().isBlank()) throw new AiProviderUnavailableException("联网搜索暂不可用，本次不扣次数");
        String trimmed = query == null ? "" : query.trim();
        if (trimmed.isEmpty()) throw new IllegalArgumentException("搜索内容不能为空");
        String boundedQuery = trimmed.codePoints().limit(128)
            .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append).toString();
        try {
            String body = objectMapper.writeValueAsString(Map.of(
                "query", boundedQuery, "count", 3, "need_content", false));
            HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl() + "/v1/tools/search"))
                .timeout(Duration.ofSeconds(20))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + apiKey())
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
            String attemptDay = budget.acquire();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) throw new AiProviderUnavailableException("联网搜索暂不可用，本次不扣次数");
            JsonNode results = objectMapper.readTree(response.body()).path("results");
            if (!results.isArray()) throw new AiProviderUnavailableException("联网搜索暂不可用，本次不扣次数");
            List<SearchResult> sources = new java.util.ArrayList<>();
            for (JsonNode result : results) {
                if (sources.size() == 3) break;
                String url = result.path("url").asText("");
                if (url.length() > 2048) continue;
                try {
                    URI uri = URI.create(url);
                    if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
                        || uri.getUserInfo() != null) continue;
                } catch (IllegalArgumentException invalidUrl) { continue; }
                String summary = firstNotBlank(result.path("summary").asText(""), result.path("snippet").asText(""));
                if (summary.isBlank()) continue;
                sources.add(new SearchResult(limit(result.path("title").asText(""), 120), url,
                    limit(summary, 600),
                    limit(result.path("date").asText(""), 32)));
            }
            if (sources.isEmpty()) throw new AiSearchNoResultsException("没有找到可核实的实时来源，本次不扣次数");
            budget.recordSearchSuccess(attemptDay);
            return List.copyOf(sources);
        } catch (AiCapacityException | AiProviderUnavailableException | AiSearchNoResultsException ex) {
            throw ex;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AiProviderUnavailableException("联网搜索已中断，本次不扣次数");
        } catch (Exception ex) {
            throw new AiProviderUnavailableException("联网搜索暂不可用，本次不扣次数");
        }
    }

    private static String limit(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }

    public String chat(String model, List<Map<String, String>> messages) {
        if (apiKey().isBlank()) {
            throw new RuntimeException("DeepSeek API key is not configured. Set DEEPSEEK_API_KEY before starting the backend.");
        }

        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put("model", model);
            payload.put("messages", messages);
            payload.put("stream", false);
            payload.put("thinking", Map.of("type", "disabled"));
            payload.put("max_tokens", Math.max(64, Math.min(1024, appProperties.getDeepseekMaxOutputTokens())));

            String body = objectMapper.writeValueAsString(payload);
            HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl() + "/chat/completions"))
                .timeout(Duration.ofSeconds(90))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + apiKey())
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

            String attemptDay = budget.acquire();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new RuntimeException("DeepSeek returned HTTP " + response.statusCode());
            }

            JsonNode root = objectMapper.readTree(response.body());
            budget.recordChatUsage(attemptDay, model, root.path("usage"));
            String content = root.path("choices").path(0).path("message").path("content").asText("").trim();
            if (content.isBlank()) {
                throw new RuntimeException("DeepSeek returned empty response.");
            }
            return content;
        } catch (AiCapacityException e) {
            throw e;
        } catch (IOException e) {
            throw new RuntimeException("Failed to parse DeepSeek response.", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("DeepSeek request was interrupted.", e);
        } catch (Exception e) {
            throw new RuntimeException("Cannot call DeepSeek at " + baseUrl() + ": " + e.getMessage(), e);
        }
    }

    public String baseUrl() {
        return appProperties.getDeepseekBaseUrl().replaceAll("/$", "");
    }

    private String apiKey() {
        String configured = firstNotBlank(
            appProperties.getDeepseekApiKey(),
            System.getProperty("app.deepseek-api-key"),
            System.getProperty("DEEPSEEK_API_KEY"),
            System.getenv("DEEPSEEK_API_KEY")
        );
        return configured == null ? "" : configured.trim();
    }

    private String firstNotBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.trim().isBlank()) {
                return value;
            }
        }
        return "";
    }

}
