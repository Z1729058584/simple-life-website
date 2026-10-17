package com.example.memoryassistant.service;

import com.example.memoryassistant.entity.PetHomeEntity;
import com.example.memoryassistant.model.PetHomeDocument;
import com.example.memoryassistant.repository.PetHomeRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PetHomeServiceTest {
    final PetHomeRepository repository = mock(PetHomeRepository.class);
    final ObjectMapper mapper = new ObjectMapper();
    final PetHomeService service = new PetHomeService(repository, mapper);
    PetHomeEntity saved(boolean published) throws Exception {
        var entity = new PetHomeEntity();
        entity.setUserId("owner"); entity.setVersion(2L);
        entity.setDocument(mapper.writeValueAsString(new PetHomeDocument("pet", "quiet", "sun", published, List.of(
            new PetHomeDocument.Entry("private", "secret", "private text", "rain", false),
            new PetHomeDocument.Entry("public", "hello", "public text", "window", true)))));
        return entity;
    }
    @Test void newHomeIsPrivateAndNotSynced() {
        when(repository.findById("new")).thenReturn(Optional.empty());
        var view = service.read("new");
        assertFalse(view.home().published()); assertNull(view.lastSyncedAt()); assertNull(view.publicId());
    }
    @Test void publicViewNeverIncludesPrivateEntries() throws Exception {
        var entity = saved(true);
        when(repository.findByPublicId(entity.getPublicId())).thenReturn(Optional.of(entity));
        var result=service.shared(entity.getPublicId());
        assertEquals(1,result.home().entries().size());
        assertEquals("public",result.home().entries().get(0).id());
        assertNull(result.version());
    }
    @Test void privateHomeCannotBeSharedEvenWithSharedEntries() throws Exception {
        var entity=saved(false);
        when(repository.findByPublicId(entity.getPublicId())).thenReturn(Optional.of(entity));
        assertThrows(AccessDeniedException.class,()->service.shared(entity.getPublicId()));
    }
    @Test void staleWriterCannotOverwriteNewerData() throws Exception {
        when(repository.findById("owner")).thenReturn(Optional.of(saved(false)));
        assertThrows(IllegalArgumentException.class,()->service.save("owner",1L,PetHomeDocument.empty()));
        verify(repository,never()).saveAndFlush(any());
    }
    @Test void readUsesAuthenticatedOwnerOnly() {
        when(repository.findById("other")).thenReturn(Optional.empty());
        assertEquals(List.of(),service.read("other").home().entries());
        verify(repository).findById("other");verify(repository,never()).findByPublicId(any());
    }
    @Test void desktopWriteRecordsSyncTimeButBrowserWriteDoesNot() {
        var entity = new PetHomeEntity();
        entity.setUserId("owner");
        when(repository.findById("owner")).thenReturn(Optional.of(entity));
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        assertNull(service.save("owner", null, PetHomeDocument.empty()).lastSyncedAt());
        assertNotNull(service.saveFromDesktop("owner", null, PetHomeDocument.empty()).lastSyncedAt());
    }
}
