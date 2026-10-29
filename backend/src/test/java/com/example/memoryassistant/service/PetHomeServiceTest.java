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
    final PetHomeService service = new PetHomeService(repository, mapper, mock(MemoryReviewService.class), new MemoryKeywordScreening("合成限制词"));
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
    @Test void browserAndDesktopBothRejectRestrictedMemoriesBeforePersistence() {
        when(repository.findById("owner")).thenReturn(Optional.empty());
        var document = new PetHomeDocument("小强", "", "", false, List.of(
            new PetHomeDocument.Entry("one", "正常", "合成限制词", "", false)));
        assertThrows(IllegalArgumentException.class, () -> service.save("owner", null, document));
        assertThrows(IllegalArgumentException.class, () -> service.saveFromDesktop("owner", null, document));
        verify(repository, never()).saveAndFlush(any());
    }
    @Test void publicViewIsClosedEvenForPreviouslyPublishedHomes() throws Exception {
        var entity = saved(true);
        assertThrows(AccessDeniedException.class,()->service.shared(entity.getPublicId()));
        verify(repository, never()).findByPublicId(any());
    }
    @Test void privateHomeCannotBeSharedEvenWithSharedEntries() throws Exception {
        var entity=saved(false);
        assertThrows(AccessDeniedException.class,()->service.shared(entity.getPublicId()));
    }
    @Test void publicFlagsAreRejectedWhilePrivateMemoriesCanBeSaved() {
        when(repository.findById("owner")).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        var privateEntry = new PetHomeDocument.Entry("one", "title", "private text", "rain", false);
        var sharedEntry = new PetHomeDocument.Entry("one", "title", "private text", "rain", true);
        assertThrows(IllegalArgumentException.class, () -> service.save("owner", null,
            new PetHomeDocument("pet", "quiet", "sun", true, List.of(privateEntry))));
        assertThrows(IllegalArgumentException.class, () -> service.save("owner", null,
            new PetHomeDocument("pet", "quiet", "sun", false, List.of(sharedEntry))));
        verify(repository, never()).saveAndFlush(any());
        assertEquals("private text", service.save("owner", null,
            new PetHomeDocument("pet", "quiet", "sun", false, List.of(privateEntry)))
            .home().entries().get(0).text());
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

    @Test void websiteOwnsNameAndProfileReturnsOnlyNameAndVersion() throws Exception {
        when(repository.findById("owner")).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        var name = "橘".repeat(40);
        var saved = service.save("owner", null, new PetHomeDocument("  " + name + "  ", "quiet", "sun", false, List.of()));
        assertEquals(name, saved.home().name());
        assertEquals("小强", service.profile("owner").name());
        assertNull(service.profile("owner").version());
        assertThrows(IllegalArgumentException.class, () -> service.save("owner", null,
            new PetHomeDocument("bad\nname", "quiet", "sun", false, List.of())));
        assertThrows(IllegalArgumentException.class, () -> service.save("owner", null,
            new PetHomeDocument("橘".repeat(41), "quiet", "sun", false, List.of())));
        assertEquals(40, service.save("owner", null,
            new PetHomeDocument("🐱".repeat(20), "quiet", "sun", false, List.of())).home().name().length());
        assertThrows(IllegalArgumentException.class, () -> service.save("owner", null,
            new PetHomeDocument("🐱".repeat(21), "quiet", "sun", false, List.of())));
    }

    @Test void desktopCannotRenameEvenWhenCreatingTheFirstHome() throws Exception {
        when(repository.findById("owner")).thenReturn(Optional.empty());
        assertThrows(AccessDeniedException.class, () -> service.saveFromDesktop("owner", null,
            new PetHomeDocument("改名", "", "", false, List.of())));
        verify(repository, never()).saveAndFlush(any());

        var entity = saved(false);
        when(repository.findById("owner")).thenReturn(Optional.of(entity));
        assertEquals("pet", service.profile("owner").name());
        assertEquals(2L, service.profile("owner").version());
        assertThrows(AccessDeniedException.class, () -> service.saveFromDesktop("owner", 2L,
            new PetHomeDocument("another", "", "", false, List.of())));
        verify(repository, never()).saveAndFlush(any());
    }
}
