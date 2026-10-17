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
    public PetHomeService(PetHomeRepository homes, ObjectMapper json) {
        this.homes = homes;
        this.json = json;
    }
    public record View(String publicId, Long version, PetHomeDocument home, String skin, String lastSyncedAt) {}
    public View read(String userId) {
        return homes.findById(userId).map(this::view)
            .orElse(new View(null, null, PetHomeDocument.empty(), "classic", null));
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
        if (document.entries().stream().map(PetHomeDocument.Entry::id).distinct().count() != document.entries().size()) {
            throw new IllegalArgumentException("记录编号不能重复");
        }
        try {
            entity.setDocument(json.writeValueAsString(document));
        } catch (JsonProcessingException ex) {
            throw new IllegalArgumentException("小家资料格式错误");
        }
        if (fromDesktop) entity.setLastSyncedAt(LocalDateTime.now(ZoneOffset.UTC));
        return view(homes.saveAndFlush(entity));
    }
    public View shared(String publicId) {
        View saved = view(homes.findByPublicId(publicId)
            .orElseThrow(() -> new AccessDeniedException("小家未公开或不存在")));
        if (!saved.home().published()) throw new AccessDeniedException("小家未公开或不存在");
        PetHomeDocument source = saved.home();
        var visible = new PetHomeDocument(source.name(), source.personality(), source.likes(), true,
            source.entries().stream().filter(PetHomeDocument.Entry::shared).toList());
        return new View(publicId, null, visible, saved.skin(), null);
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
}
