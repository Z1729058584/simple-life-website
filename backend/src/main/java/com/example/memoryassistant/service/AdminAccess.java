package com.example.memoryassistant.service;

import com.example.memoryassistant.repository.UserRepository;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

@Service
public class AdminAccess {
    private final Set<String> ids;
    private final UserRepository users;
    public AdminAccess(UserRepository users, @Value("${app.admin.user-ids:}") String configured) {
        this.users = users;
        ids = Arrays.stream(configured.split(",")).map(String::trim).filter(s -> !s.isEmpty() && !s.equals("*"))
            .collect(Collectors.toUnmodifiableSet());
    }
    public void require(String userId) {
        if (!ids.contains(userId) || !users.existsById(userId)) throw new AccessDeniedException("仅管理员可访问");
    }
}
