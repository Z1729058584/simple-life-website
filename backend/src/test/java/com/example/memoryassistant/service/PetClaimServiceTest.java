package com.example.memoryassistant.service;

import com.example.memoryassistant.config.AppProperties;
import com.example.memoryassistant.entity.PetClaimEntity;
import com.example.memoryassistant.repository.PetClaimRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.security.access.AccessDeniedException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PetClaimServiceTest {
    @TempDir Path temporary;
    final PetClaimRepository repository = mock(PetClaimRepository.class);

    private PetClaimService service(Path archive) {
        return service(archive, "fcab7fcc2b4cffd9bb45003bfc2e468a04ef6f77ca8200a7341f027631584d25");
    }

    private PetClaimService service(Path archive, String sha256) {
        AppProperties properties = new AppProperties();
        properties.setJwtSecret("unit-test-secret");
        properties.setPetDownloadFile(archive.toString());
        properties.setPetReleaseSha256(sha256);
        return new PetClaimService(repository, properties);
    }

    @Test void claimingOnceCreatesOneAccountRecord() {
        when(repository.findById("owner")).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
        PetClaimService claims = service(temporary.resolve("missing.zip"));
        assertTrue(claims.claim("owner").claimed());
        verify(repository).saveAndFlush(argThat(entity -> entity.getUserId().equals("owner")));
    }

    @Test void existingClaimIsIdempotent() {
        PetClaimEntity saved = new PetClaimEntity();
        saved.setUserId("owner");
        saved.setClaimedAt(LocalDateTime.now());
        when(repository.findById("owner")).thenReturn(Optional.of(saved));
        assertTrue(service(temporary.resolve("missing.zip")).claim("owner").claimed());
        verify(repository, never()).saveAndFlush(any());
    }

    @Test void downloadRequiresClaimAndValidTicket() throws Exception {
        Path archive = Files.write(temporary.resolve("pet.zip"), new byte[]{'P', 'K'});
        PetClaimService claims = service(archive);
        var release = claims.release();
        assertEquals("2.12.15", release.version());
        assertEquals("pet.zip", release.fileName());
        assertEquals(2, release.bytes());
        assertTrue(claims.isZip());
        assertThrows(AccessDeniedException.class, () -> claims.ticket("unclaimed"));
        when(repository.existsById("owner")).thenReturn(true);
        String url = claims.ticket("owner").url();
        String ticket = url.substring(url.indexOf("ticket=") + 7);
        assertEquals(archive.toAbsolutePath(), claims.download(ticket));
        assertThrows(AccessDeniedException.class, () -> claims.download(ticket + "bad"));
        when(repository.existsById("owner")).thenReturn(false);
        assertThrows(AccessDeniedException.class, () -> claims.download(ticket));
    }

    @Test void corruptReleaseIsNotOffered() throws Exception {
        Path archive = Files.write(temporary.resolve("pet.exe"), new byte[]{'M', 'Z'});
        when(repository.existsById("owner")).thenReturn(true);
        PetClaimService claims = service(archive);
        assertFalse(claims.isZip());
        assertThrows(IllegalStateException.class, claims::release);
        assertThrows(IllegalStateException.class, () -> claims.ticket("owner"));
    }

    @Test void existingTicketDoesNotDownloadAChangedPackage() throws Exception {
        Path archive = Files.write(temporary.resolve("old.exe"), new byte[]{'P', 'K'});
        when(repository.existsById("owner")).thenReturn(true);
        PetClaimService claims = service(archive);
        String url = claims.ticket("owner").url();
        String ticket = url.substring(url.indexOf("ticket=") + 7);
        Path next = Files.write(temporary.resolve("new.exe"), new byte[]{'M', 'Z', 1});
        PetClaimService upgraded = service(next, "9f75f952db3a26e639bb80045842ea59b85db57177235ab00b659316414a301d");
        assertThrows(AccessDeniedException.class, () -> upgraded.download(ticket));
    }

    @Test void websiteAndDesktopTicketsSelectTheirOwnVerifiedFiles() throws Exception {
        Path exe = Files.write(temporary.resolve("pet.exe"), new byte[]{'P', 'K'});
        Path zip = Files.write(temporary.resolve("pet.zip"), new byte[]{'M', 'Z', 1});
        AppProperties properties = new AppProperties();
        properties.setJwtSecret("unit-test-secret");
        properties.setPetDownloadFile(exe.toString());
        properties.setPetReleaseSha256("fcab7fcc2b4cffd9bb45003bfc2e468a04ef6f77ca8200a7341f027631584d25");
        properties.setPetWebsiteDownloadFile(zip.toString());
        properties.setPetWebsiteReleaseSha256("9f75f952db3a26e639bb80045842ea59b85db57177235ab00b659316414a301d");
        PetClaimService claims = new PetClaimService(repository, properties);
        when(repository.existsById("owner")).thenReturn(true);
        String websiteTicket = claims.ticket("owner").url().split("ticket=")[1];
        String desktopTicket = claims.desktopTicket("owner").url().split("ticket=")[1];
        assertEquals(zip.toAbsolutePath(), claims.download(websiteTicket));
        assertEquals(exe.toAbsolutePath(), claims.download(desktopTicket));
        assertEquals("pet.exe", claims.release().fileName());
        assertEquals("pet.zip", claims.websiteRelease().fileName());
    }
}
