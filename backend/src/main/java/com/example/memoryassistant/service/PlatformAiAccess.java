package com.example.memoryassistant.service;

import com.example.memoryassistant.repository.UserRepository;
import java.util.Arrays;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class PlatformAiAccess {
    private final UserRepository users;
    private final String allowedEmail;

    public PlatformAiAccess(UserRepository users,
        @Value("${app.platform-ai.allowed-email:}") String allowedEmail) {
        this.users = users;
        this.allowedEmail = allowedEmail.trim();
    }

    public boolean allowed(String userId) {
        if (allowedEmail.isEmpty()) return false;
        if ("*".equals(allowedEmail)) return users.existsById(userId);
        return users.findById(userId).map(user -> Arrays.stream(allowedEmail.split(","))
            .map(String::trim).anyMatch(email -> email.equalsIgnoreCase(user.getEmail()))).orElse(false);
    }
}
