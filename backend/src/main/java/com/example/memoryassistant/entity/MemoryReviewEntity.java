package com.example.memoryassistant.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

@Entity @Getter @Setter
@Table(name = "memory_reviews", indexes = {
    @Index(name = "idx_memory_review_owner", columnList = "userId,entryId"),
    @Index(name = "idx_memory_review_queue", columnList = "status,submittedAt")
})
public class MemoryReviewEntity {
    public enum Status { PENDING, APPROVED, REJECTED, WITHDRAWN, STALE, EXPIRED }
    @Id private String id = UUID.randomUUID().toString();
    @Column(nullable = false) private String userId;
    @Column(nullable = false, length = 64) private String entryId;
    @Column(nullable = false, length = 64) private String contentHash;
    // Only an explicitly submitted entry, never the owner's complete home document.
    @Column(length = 16000) private String snapshot;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Status status = Status.PENDING;
    @Column(nullable = false) private Instant submittedAt = Instant.now();
    private Instant reviewedAt;
    private String reason;
    private String checklist;
    @Version private Long version;
}
