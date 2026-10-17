package com.example.memoryassistant.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@Entity
@Table(name = "pet_homes")
public class PetHomeEntity {
    @Id
    private String userId;
    @Column(nullable = false, unique = true)
    private String publicId = UUID.randomUUID().toString();
    @Column(nullable = false, length = 100000)
    private String document;
    @Version
    private Long version;
    private LocalDateTime lastSyncedAt;
}
