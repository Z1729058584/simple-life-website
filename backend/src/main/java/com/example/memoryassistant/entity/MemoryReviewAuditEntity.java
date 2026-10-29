package com.example.memoryassistant.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

@Entity @Getter @Setter
@Table(name = "memory_review_audit", indexes = @Index(name = "idx_memory_review_audit_owner", columnList = "userId"))
public class MemoryReviewAuditEntity {
    @Id private String id = UUID.randomUUID().toString();
    @Column(nullable = false) private String reviewId;
    @Column(nullable = false) private String userId;
    @Column(nullable = false) private String actorId;
    @Column(nullable = false) private String action;
    private String reason;
    private String checklist;
    @Column(nullable = false) private Instant createdAt = Instant.now();
}
