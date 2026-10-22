package com.example.memoryassistant.service;

import com.example.memoryassistant.model.ChatRequest;
import com.example.memoryassistant.model.ChatResponse;
import org.springframework.stereotype.Service;

@Service
public class MeteredChatService {
    private final AssistantService assistant;
    private final AiRequestCoordinator requests;
    private final DeepSeekClient deepSeek;
    private final PlatformAiAccess access;

    public MeteredChatService(AssistantService assistant, AiRequestCoordinator requests, DeepSeekClient deepSeek, PlatformAiAccess access) {
        this.assistant = assistant;
        this.requests = requests;
        this.deepSeek = deepSeek;
        this.access = access;
    }

    public ChatResponse chat(String userId, ChatRequest request, String model, String idempotencyKey) {
        if (!deepSeek.isAvailable()) return assistant.chat(userId, request, model);
        if (!access.allowed(userId)) throw new org.springframework.security.access.AccessDeniedException("平台 AI 暂未向此账号开放");
        String key = AiCreditService.canonicalRequestId(idempotencyKey);
        String serverModel = deepSeek.defaultModel();
        return requests.execute(userId, key, () -> assistant.chat(userId, request, serverModel));
    }
}
