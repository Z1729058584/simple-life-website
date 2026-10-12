package com.example.memoryassistant.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.example.memoryassistant.config.AppProperties;
import com.example.memoryassistant.entity.MemoryEntity;
import com.example.memoryassistant.repository.ConversationTurnRepository;
import com.example.memoryassistant.repository.MemoryRepository;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class MemoryServiceTest {

    @Test
    void retrievesChineseMemoryWhenTheQuerySharesMeaningfulCharacters() {
        MemoryEntity memory = memory("下周去杭州出差");
        MemoryService service = serviceWith(memory);

        var result = service.retrieveRelevantMemories("user-1", "杭州天气怎么样");

        assertThat(result).containsExactly(memory);
    }

    @Test
    void doesNotInjectUnrelatedHighConfidenceMemory() {
        MemoryEntity memory = memory("下周去杭州出差");
        MemoryService service = serviceWith(memory);

        var result = service.retrieveRelevantMemories("user-1", "晚饭吃什么");

        assertThat(result).isEmpty();
    }

    private MemoryService serviceWith(MemoryEntity memory) {
        MemoryRepository memoryRepository = mock(MemoryRepository.class);
        ConversationTurnRepository turnRepository = mock(ConversationTurnRepository.class);
        when(memoryRepository.findByUserId("user-1")).thenReturn(List.of(memory));
        when(memoryRepository.findByUserIdAndStatus("user-1", "active")).thenReturn(List.of(memory));

        AppProperties properties = new AppProperties();
        properties.setMemoryLimit(5);
        properties.setMemoryDecayEnabled(false);
        return new MemoryService(memoryRepository, turnRepository, properties);
    }

    private MemoryEntity memory(String value) {
        MemoryEntity memory = new MemoryEntity();
        memory.setId(1L);
        memory.setUserId("user-1");
        memory.setCategory("note");
        memory.setMemoryKey("travel");
        memory.setValue(value);
        memory.setConfidence(1.0);
        memory.setPinned(false);
        memory.setStatus("active");
        memory.setAccessCount(0);
        memory.setCreatedAt(LocalDateTime.now());
        memory.setUpdatedAt(LocalDateTime.now());
        return memory;
    }
}
