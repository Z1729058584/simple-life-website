package com.example.memoryassistant.service;

import com.example.memoryassistant.config.AppProperties;
import com.example.memoryassistant.model.ChatRequest;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class AssistantWebSearchTest {
    @Test void onlyExplicitLiveSearchAddsEvidenceAndLinks() {
        MemoryService memories = mock(MemoryService.class);
        MemoryExtractor extractor = mock(MemoryExtractor.class);
        DeepSeekClient provider = mock(DeepSeekClient.class);
        when(memories.retrieveRelevantMemories(eq("owner"), any())).thenReturn(List.of());
        when(memories.recentTurns("owner")).thenReturn(List.of());
        when(extractor.extract(any(), any())).thenReturn(List.of());
        when(provider.listModels()).thenReturn(List.of());
        when(provider.defaultModel()).thenReturn("deepseek-flash");
        when(provider.chat(eq("deepseek-flash"), any())).thenReturn("今天有新消息 [1]");
        when(provider.search("今天有什么新闻？")).thenReturn(List.of(
            new DeepSeekClient.SearchResult("公开来源", "https://example.com/news", "今天的摘要", "2026-10-23")));
        AssistantService assistant = new AssistantService(memories, extractor, provider, new AppProperties());

        ChatRequest ordinary = new ChatRequest();
        ordinary.setMessage("普通问题");
        assertFalse(assistant.chat("owner", ordinary, null).reply().contains("搜索结果"));
        verify(provider, never()).search("普通问题");

        ChatRequest live = new ChatRequest();
        live.setMessage("今天有什么新闻？");
        live.setWebSearch(true);
        String reply = assistant.chat("owner", live, null).reply();
        assertTrue(reply.contains("[1] 公开来源 — https://example.com/news"));
        @SuppressWarnings("unchecked") var captured = org.mockito.ArgumentCaptor.forClass((Class<List<Map<String, String>>>) (Class<?>) List.class);
        verify(provider, times(2)).chat(eq("deepseek-flash"), captured.capture());
        var withSearch = captured.getAllValues().get(1);
        assertTrue(withSearch.stream().anyMatch(item -> item.get("content").contains("今天的摘要")));
        assertEquals("今天有什么新闻？", withSearch.getLast().get("content"));
    }

    @Test void failedLiveAnswerDoesNotReturnAnUncitedFallbackOrStoreChat() {
        MemoryService memories = mock(MemoryService.class);
        MemoryExtractor extractor = mock(MemoryExtractor.class);
        DeepSeekClient provider = mock(DeepSeekClient.class);
        when(memories.retrieveRelevantMemories(eq("owner"), any())).thenReturn(List.of());
        when(memories.recentTurns("owner")).thenReturn(List.of());
        when(provider.listModels()).thenReturn(List.of());
        when(provider.defaultModel()).thenReturn("deepseek-flash");
        when(provider.search(any())).thenReturn(List.of(
            new DeepSeekClient.SearchResult("来源", "https://example.com", "摘要", "2026-10-23")));
        when(provider.chat(eq("deepseek-flash"), any())).thenThrow(new RuntimeException("provider timeout"));
        ChatRequest request = new ChatRequest();
        request.setMessage("最新情况？");
        request.setWebSearch(true);
        AssistantService assistant = new AssistantService(memories, extractor, provider, new AppProperties());

        assertThrows(AiProviderUnavailableException.class, () -> assistant.chat("owner", request, null));
        verify(extractor, never()).extract(any(), any());
        verify(memories, never()).addTurn(any(), any(), any());
    }
}
