package com.example.memoryassistant.service;

import com.example.memoryassistant.entity.UserEntity;
import com.example.memoryassistant.repository.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PlatformAiAccessTest {
    @Test void platformUseIsClosedByDefaultAndCanBeRestrictedToOneEmail() {
        UserRepository users = mock(UserRepository.class);
        UserEntity owner = new UserEntity(); owner.setEmail("acceptance@example.test");
        when(users.findById("owner")).thenReturn(Optional.of(owner));
        when(users.existsById("owner")).thenReturn(true);
        assertFalse(new PlatformAiAccess(users, "").allowed("owner"));
        PlatformAiAccess scoped = new PlatformAiAccess(users, " ACCEPTANCE@example.test ");
        assertTrue(scoped.allowed("owner"));
        assertFalse(scoped.allowed("other"));
        assertTrue(new PlatformAiAccess(users, "other@example.test, ACCEPTANCE@example.test").allowed("owner"));
        assertTrue(new PlatformAiAccess(users, "*").allowed("owner"));
        assertFalse(new PlatformAiAccess(users, "*").allowed("deleted"));
    }
}
