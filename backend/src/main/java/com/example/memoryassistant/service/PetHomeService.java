package com.example.memoryassistant.service;

import com.example.memoryassistant.entity.PetHomeEntity;
import com.example.memoryassistant.model.PetHomeDocument;
import com.example.memoryassistant.repository.PetHomeRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PetHomeService {
    private final PetHomeRepository homes;
    private final ObjectMapper json;
    private final MemoryReviewService reviews;
    private final MemoryKeywordScreening screening;
    public PetHomeService(PetHomeRepository homes, ObjectMapper json, MemoryReviewService reviews, MemoryKeywordScreening screening) {
        this.homes = homes;
        this.json = json;
        this.reviews = reviews;
        this.screening = screening;
    }
    public record View(String publicId, Long version, PetHomeDocument home, String skin, String lastSyncedAt) {}
    public record Profile(String name, Long version) {}
    public View read(String userId) {
        return homes.findById(userId).map(this::view)
            .orElse(new View(null, null, PetHomeDocument.empty(), "classic", null));
    }
    public Profile profile(String userId) {
        return homes.findById(userId)
            .map(entity -> new Profile(view(entity).home().name(), entity.getVersion()))
            .orElse(new Profile(PetHomeDocument.empty().name(), null));
    }
    @Transactional
    public View save(String userId, Long expectedVersion, PetHomeDocument document) {
        return saveDocument(userId, expectedVersion, document, false);
    }
    @Transactional
    public View saveFromDesktop(String userId, Long expectedVersion, PetHomeDocument document) {
        return saveDocument(userId, expectedVersion, document, true);
    }
    private View saveDocument(String userId, Long expectedVersion, PetHomeDocument document, boolean fromDesktop) {
        PetHomeEntity entity = homes.findById(userId).orElseGet(() -> {
            PetHomeEntity created = new PetHomeEntity();
            created.setUserId(userId);
            return created;
        });
        if (!java.util.Objects.equals(expectedVersion, entity.getVersion())) {
            throw new IllegalArgumentException("小家已在其他页面更新，请刷新后重试");
        }
        // Review approval is not publication authority. Public sharing remains closed.
        if (document.published() || document.entries().stream().anyMatch(PetHomeDocument.Entry::shared)) {
            throw new IllegalArgumentException("公开分享暂未开放，请取消公开或分享后保存；私密回忆仍可正常保存");
        }
        String name = normalizeName(document.name());
        if (fromDesktop) {
            String websiteName = entity.getDocument() == null ? PetHomeDocument.empty().name() : view(entity).home().name();
            if (!name.equals(websiteName)) throw new AccessDeniedException("宠物名字只能在网站修改，请先同步网站名字");
        }
        if (document.entries().stream().map(PetHomeDocument.Entry::id).distinct().count() != document.entries().size()) {
            throw new IllegalArgumentException("记录编号不能重复");
        }
        PetHomeDocument normalized = new PetHomeDocument(name, document.personality(), document.likes(),
            document.published(), document.entries());
        screening.checkChanges(entity.getDocument() == null ? null : view(entity).home(), normalized);
        try {
            entity.setDocument(json.writeValueAsString(normalized));
        } catch (JsonProcessingException ex) {
            throw new IllegalArgumentException("小家资料格式错误");
        }
        if (fromDesktop) entity.setLastSyncedAt(LocalDateTime.now(ZoneOffset.UTC));
        reviews.invalidateChanged(userId, normalized);
        return view(homes.saveAndFlush(entity));
    }
    public View shared(String publicId) {
        throw new AccessDeniedException("公开分享暂未开放");
    }
    private View view(PetHomeEntity entity) {
        try {
            return new View(entity.getPublicId(), entity.getVersion(),
                json.readValue(entity.getDocument(), PetHomeDocument.class), "classic",
                entity.getLastSyncedAt() == null ? null : entity.getLastSyncedAt().atOffset(ZoneOffset.UTC).toString());
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("无法读取小家资料", ex);
        }
    }

    private String normalizeName(String value) {
        if (value == null) throw new IllegalArgumentException("请填写宠物名字");
        String name = value.strip();
        if (name.isEmpty() || name.length() > 40 || name.codePoints().anyMatch(code ->
            Character.isISOControl(code) || code == 0x2028 || code == 0x2029)) {
            throw new IllegalArgumentException("宠物名字须为单行非空文字，最多 40 个字符");
        }
        return name;
    }
}
