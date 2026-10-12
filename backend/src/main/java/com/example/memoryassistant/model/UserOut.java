package com.example.memoryassistant.model;

import com.example.memoryassistant.entity.UserEntity;
import java.time.LocalDateTime;

public record UserOut(String id, String email, LocalDateTime createdAt) {
    public static UserOut fromEntity(UserEntity user) {
        return new UserOut(user.getId(), user.getEmail(), user.getCreatedAt());
    }
}
