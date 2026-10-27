package com.example.memoryassistant.service;

import com.example.memoryassistant.entity.PetDeviceEntity;
import com.example.memoryassistant.repository.PetDeviceRepository;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PetDeviceServiceTest {
    private final PetDeviceRepository repository = mock(PetDeviceRepository.class);
    private final PetClaimService claims = mock(PetClaimService.class);
    private final AuthService auth = mock(AuthService.class);
    private final PlatformAiAccess aiAccess = mock(PlatformAiAccess.class);
    private final PetDeviceService service = new PetDeviceService(repository, claims, auth, aiAccess);

    @Test void pairingRequiresClaimAndStoresOnlyHash() {
        when(claims.status("owner")).thenReturn(new PetClaimService.ClaimStatus(false, null));
        assertThrows(AccessDeniedException.class, () -> service.createPairing("owner"));
        verify(repository, never()).saveAndFlush(any());

        when(claims.status("owner")).thenReturn(new PetClaimService.ClaimStatus(true, "now"));
        var pairing = service.createPairing("owner");
        assertEquals(43, pairing.code().length());
        var device = org.mockito.ArgumentCaptor.forClass(PetDeviceEntity.class);
        verify(repository).saveAndFlush(device.capture());
        assertNotEquals(pairing.code(), device.getValue().getPairingHash());
        assertEquals(64, device.getValue().getPairingHash().length());
        assertNull(device.getValue().getTokenHash());
    }

    @Test void redemptionIsOneTimeAndTokenCanBeRevoked() {
        when(claims.status("owner")).thenReturn(new PetClaimService.ClaimStatus(true, "now"));
        var pairing = service.createPairing("owner");
        var device = new PetDeviceEntity();
        device.setUserId("owner");
        device.setPairingExpiresAt(LocalDateTime.now(ZoneOffset.UTC).plusMinutes(5));
        when(repository.findByPairingHash(anyString())).thenReturn(Optional.of(device));
        var activation = service.activate(pairing.code(), "  我的电脑  ");
        assertEquals(device.getId(), activation.deviceId());
        assertEquals("我的电脑", device.getName());
        assertNotEquals(activation.token(), device.getTokenHash());
        assertThrows(AccessDeniedException.class, () -> service.activate(pairing.code(), "again"));
        when(repository.findByTokenHash(anyString())).thenReturn(Optional.of(device));
        assertEquals("owner", service.requireOwner(activation.token()));
        when(repository.findById(device.getId())).thenReturn(Optional.of(device));
        when(repository.revokeOwned(eq("owner"), eq(device.getId()), any())).thenAnswer(call -> {
            device.setRevokedAt(LocalDateTime.now(ZoneOffset.UTC)); return 1;
        });
        assertThrows(AccessDeniedException.class, () -> service.revoke("other", device.getId()));
        service.revoke("owner", device.getId());
        assertThrows(AccessDeniedException.class, () -> service.requireOwner(activation.token()));
    }

    @Test void expiredCodeAndUnknownTokenAreRejected() {
        var device = new PetDeviceEntity();
        device.setUserId("owner");
        device.setPairingExpiresAt(LocalDateTime.now(ZoneOffset.UTC).minusSeconds(1));
        when(repository.findByPairingHash(anyString())).thenReturn(Optional.of(device));
        assertThrows(AccessDeniedException.class, () -> service.activate("a".repeat(43), "desktop"));
        assertThrows(AccessDeniedException.class, () -> service.requireOwner("b".repeat(43)));
        assertThrows(AccessDeniedException.class, () -> service.requireOwner(null));
    }

    @Test void gameSaveRequiresExplicitDeviceScope() {
        when(claims.status("owner")).thenReturn(new PetClaimService.ClaimStatus(true, "now"));
        var pairing = service.createPairing("owner", java.util.List.of(PetDeviceService.GAME_SAVE_SCOPE));
        var device = new PetDeviceEntity();
        device.setUserId("owner");
        device.setScopes(PetDeviceService.GAME_SAVE_SCOPE);
        device.setPairingExpiresAt(LocalDateTime.now(ZoneOffset.UTC).plusMinutes(5));
        when(repository.findByPairingHash(anyString())).thenReturn(Optional.of(device));
        var token = service.activate(pairing.code(), "game").token();
        when(repository.findByTokenHash(anyString())).thenReturn(Optional.of(device));
        assertEquals("owner", service.requirePairedOwner(token));
        assertEquals("owner", service.requireOwner(token, PetDeviceService.GAME_SAVE_SCOPE));
        assertThrows(AccessDeniedException.class, () -> service.requireOwner(token, PetDeviceService.PET_HOME_SCOPE));
    }

    @Test void paidEntitlementsAndAiChatRequireSeparateConsent() {
        when(claims.status("owner")).thenReturn(new PetClaimService.ClaimStatus(true, "now"));
        var pairing = service.createPairing("owner", java.util.List.of(PetDeviceService.ENTITLEMENTS_SCOPE));
        var device = new PetDeviceEntity();
        device.setUserId("owner");
        device.setScopes(PetDeviceService.ENTITLEMENTS_SCOPE);
        device.setPairingExpiresAt(LocalDateTime.now(ZoneOffset.UTC).plusMinutes(5));
        when(repository.findByPairingHash(anyString())).thenReturn(Optional.of(device));
        var token = service.activate(pairing.code(), "skin-viewer").token();
        when(repository.findByTokenHash(anyString())).thenReturn(Optional.of(device));
        assertEquals("owner", service.requireOwner(token, PetDeviceService.ENTITLEMENTS_SCOPE));
        assertEquals("owner", service.requireReleaseOwner(token));
        assertThrows(AccessDeniedException.class, () -> service.requireOwner(token, PetDeviceService.AI_CHAT_SCOPE));
    }

    @Test void updatesRequireSeparateDeviceScope() {
        when(claims.status("owner")).thenReturn(new PetClaimService.ClaimStatus(true, "now"));
        var pairing = service.createPairing("owner", java.util.List.of(PetDeviceService.UPDATES_SCOPE));
        var device = new PetDeviceEntity();
        device.setUserId("owner");
        device.setScopes(PetDeviceService.UPDATES_SCOPE);
        device.setPairingExpiresAt(LocalDateTime.now(ZoneOffset.UTC).plusMinutes(5));
        when(repository.findByPairingHash(anyString())).thenReturn(Optional.of(device));
        var token = service.activate(pairing.code(), "updater").token();
        when(repository.findByTokenHash(anyString())).thenReturn(Optional.of(device));
        assertEquals("owner", service.requireOwner(token, PetDeviceService.UPDATES_SCOPE));
        assertEquals("owner", service.requireReleaseOwner(token));
        assertThrows(AccessDeniedException.class, () -> service.requireOwner(token, PetDeviceService.ENTITLEMENTS_SCOPE));
    }
}
