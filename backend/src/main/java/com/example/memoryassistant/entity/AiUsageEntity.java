package com.example.memoryassistant.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter @Setter @Entity @Table(name = "ai_usages", indexes = @Index(name = "idx_ai_usage_reclaim", columnList = "status,created_at"))
public class AiUsageEntity {
    @Id @Column(length = 80)
    private String id;
    @Column(nullable = false, length = 36)
    private String userId;
    @Column(nullable = false, length = 36)
    private String requestId;
    @Column(nullable = false, length = 7)
    private String freeMonth;
    @Column(nullable = false)
    private boolean freeCredit;
    @Column(nullable = false, length = 16)
    private String status;
    @Column(length = 100000)
    private String responseJson;
    @Column(nullable = false)
    private LocalDateTime createdAt;
}
