package com.example.memoryassistant.service;

import com.example.memoryassistant.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminAccessTest {
    @Test void defaultEmptyWildcardEmailAndRecreatedAccountNeverGrantAdmin() {
        var users = mock(UserRepository.class); when(users.existsById("stable-owner")).thenReturn(true);
        for (String config : new String[]{"", "*", "z1729058584@gmail.com"})
            assertThrows(AccessDeniedException.class, () -> new AdminAccess(users, config).require("stable-owner"));
        var access = new AdminAccess(users, " stable-owner ");
        assertDoesNotThrow(() -> access.require("stable-owner"));
        assertThrows(AccessDeniedException.class, () -> access.require("recreated-owner"));
        when(users.existsById("stable-owner")).thenReturn(false);
        assertThrows(AccessDeniedException.class, () -> access.require("stable-owner"));
    }
}
