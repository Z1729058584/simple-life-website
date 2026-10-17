package com.example.memoryassistant.service;

import com.example.memoryassistant.entity.GameSaveEntity;
import com.example.memoryassistant.repository.GameSaveRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class GameSaveServiceTest {
    private final GameSaveRepository repository = mock(GameSaveRepository.class);
    private final ObjectMapper mapper = new ObjectMapper();
    private final GameSaveService service = new GameSaveService(repository, mapper);

    @Test void emptyAccountHasNoSave() {
        when(repository.findById("owner")).thenReturn(Optional.empty());
        assertNull(service.read("owner").save());
        assertEquals(0, service.progress("owner").completedChapters());
    }

    @Test void saveKeepsOriginalDocumentAndReportsProgress() throws Exception {
        when(repository.findById("owner")).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        var document = mapper.readTree("""
            {"Version":7,"CustomGameTitle":"小强的秘密生活","Chapters":[2,1,0],
             "Bond":8,"Care":2,"Memories":[{"Title":"第一次出门"}],"UnknownFutureField":true}
            """);
        var saved = service.save("owner", null, document);
        assertEquals(document, saved.save());
        assertNotNull(saved.updatedAt());
        var entity = org.mockito.ArgumentCaptor.forClass(GameSaveEntity.class);
        verify(repository).saveAndFlush(entity.capture());
        when(repository.findById("owner")).thenReturn(Optional.of(entity.getValue()));
        var progress = service.progress("owner");
        assertEquals(3, progress.completedChapters());
        assertEquals(8, progress.bond());
        assertEquals(1, progress.memories());
    }

    @Test void staleWriteCannotOverwriteRemoteSave() throws Exception {
        var entity = new GameSaveEntity();
        entity.setUserId("owner"); entity.setVersion(3L);
        when(repository.findById("owner")).thenReturn(Optional.of(entity));
        var document = mapper.readTree("{" + "\"Version\":7,\"Chapters\":[0,0,0],\"Memories\":[]}");
        assertThrows(GameSaveConflictException.class, () -> service.save("owner", 2L, document));
        verify(repository, never()).saveAndFlush(any());
    }

    @Test void invalidAndOversizedSavesAreRejected() throws Exception {
        when(repository.findById("owner")).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class,
            () -> service.save("owner", null, mapper.readTree("{\"Version\":7,\"Memories\":[]}")));
        assertThrows(IllegalArgumentException.class,
            () -> service.save("owner", null, mapper.readTree("{\"Version\":7.5,\"Chapters\":[0,0,0],\"Memories\":[]}")));
        var large = mapper.createObjectNode();
        large.put("Version", 7);
        large.set("Chapters", mapper.readTree("[0,0,0]"));
        large.set("Memories", mapper.createArrayNode());
        large.put("CustomGameTitle", "x".repeat(512 * 1024));
        assertThrows(IllegalArgumentException.class, () -> service.save("owner", null, large));
    }
}
