package com.example.memoryassistant.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "pet_devices")
public class PetDeviceEntity {
    @Id
    private String id = UUID.randomUUID().toString();

    @Column(nullable = false, length = 36)
    private String userId;

    @Column(nullable = false, unique = true, length = 64)
    private String pairingHash;

    @Column(nullable = false)
    private LocalDateTime pairingExpiresAt;

    @Column(unique = true, length = 64)
    private String tokenHash;

    @Column(length = 60)
    private String name;

    @Column(length = 80)
    private String scopes;

    private LocalDateTime pairedAt;
    private LocalDateTime revokedAt;

    @Version
    private Long version;
}
