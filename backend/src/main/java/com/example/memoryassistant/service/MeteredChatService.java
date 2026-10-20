package com.example.memoryassistant.service;

import com.example.memoryassistant.model.ChatRequest;
import com.example.memoryassistant.model.ChatResponse;
import org.springframework.stereotype.Service;

@Service
public class MeteredChatService {
    private final AssistantService assistant;
    private final AiCreditService credits;
    private final DeepSeekClient deepSeek;

    public MeteredChatService(AssistantService assistant, AiCreditService credits, DeepSeekClient deepSeek) {
        this.assistant = assistant;
        this.credits = credits;
        this.deepSeek = deepSeek;
    }

    public ChatResponse chat(String userId, ChatRequest request, String model, String idempotencyKey) {
        if (!deepSeek.isAvailable()) return assistant.chat(userId, request, model);
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new IllegalArgumentException("AI 请求必须提供 Idempotency-Key");
        }
        String key = idempotencyKey;
        AiCreditService.Reservation reservation = credits.reserve(userId, key);
        if (!reservation.fresh()) return reservation.replay();
        try {
            ChatResponse response = assistant.chat(userId, request, model);
            credits.finish(userId, key, response);
            return response;
        } catch (RuntimeException ex) {
            credits.fail(userId, key);
            throw ex;
        }
    }
}
