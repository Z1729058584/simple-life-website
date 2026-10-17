package com.example.memoryassistant.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "game_saves")
public class GameSaveEntity {
    @Id
    @Column(length = 36)
    private String userId;

    @Column(nullable = false, length = 1000000)
    private String saveJson;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @Version
    private Long version;
}
