package com.example.memoryassistant.service;

import com.example.memoryassistant.entity.GameSaveEntity;
import com.example.memoryassistant.repository.GameSaveRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GameSaveService {
    private static final int MAX_SAVE_BYTES = 512 * 1024;
    private final GameSaveRepository saves;
    private final ObjectMapper json;

    public GameSaveService(GameSaveRepository saves, ObjectMapper json) {
        this.saves = saves;
        this.json = json;
    }

    public record View(Long version, String updatedAt, JsonNode save) {}
    public record Progress(Long version, String updatedAt, String title, int completedChapters,
                           int bond, int care, int memories) {}

    public View read(String userId) {
        return saves.findById(userId).map(this::view).orElse(new View(null, null, null));
    }

    public Progress progress(String userId) {
        View view = read(userId);
        if (view.save() == null) return new Progress(null, null, "秘密生活", 0, 0, 0, 0);
        JsonNode save = view.save();
        int chapters = 0;
        for (JsonNode chapter : save.path("Chapters")) chapters += chapter.asInt(0);
        String title = save.path("CustomGameTitle").asText("").strip();
        return new Progress(view.version(), view.updatedAt(), title.isEmpty() ? "秘密生活" : title,
            chapters, save.path("Bond").asInt(0), save.path("Care").asInt(0),
            save.path("Memories").isArray() ? save.path("Memories").size() : 0);
    }

    @Transactional
    public View save(String userId, Long expectedVersion, JsonNode document) {
        String serialized = validateAndSerialize(document);
        GameSaveEntity entity = saves.findById(userId).orElseGet(() -> {
            GameSaveEntity created = new GameSaveEntity();
            created.setUserId(userId);
            return created;
        });
        if (!java.util.Objects.equals(expectedVersion, entity.getVersion())) throw new GameSaveConflictException();
        entity.setSaveJson(serialized);
        entity.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        return view(saves.saveAndFlush(entity));
    }

    private String validateAndSerialize(JsonNode document) {
        if (document == null || !document.isObject() || !document.path("Version").isIntegralNumber()
            || document.path("Version").asInt() < 1 || document.path("Version").asInt() > 20
            || !document.path("Chapters").isArray() || document.path("Chapters").size() != 3
            || !document.path("Memories").isArray() || document.path("Memories").size() > 1000
            || !document.path("CustomGameTitle").isMissingNode()
                && (!document.path("CustomGameTitle").isTextual()
                    || document.path("CustomGameTitle").asText().length() > 64)) {
            throw new IllegalArgumentException("游戏存档格式无效");
        }
        for (JsonNode chapter : document.path("Chapters")) {
            if (!chapter.isIntegralNumber() || chapter.asInt() < 0 || chapter.asInt() > 100)
                throw new IllegalArgumentException("游戏章节进度无效");
        }
        try {
            String serialized = json.writeValueAsString(document);
            if (serialized.getBytes(StandardCharsets.UTF_8).length > MAX_SAVE_BYTES)
                throw new IllegalArgumentException("游戏存档不能超过 512 KiB");
            return serialized;
        } catch (JsonProcessingException ex) {
            throw new IllegalArgumentException("游戏存档格式无效", ex);
        }
    }

    private View view(GameSaveEntity entity) {
        try {
            return new View(entity.getVersion(), entity.getUpdatedAt().atOffset(ZoneOffset.UTC).toString(),
                json.readTree(entity.getSaveJson()));
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("云端游戏存档损坏，已停止同步以保护本地进度", ex);
        }
    }
}
