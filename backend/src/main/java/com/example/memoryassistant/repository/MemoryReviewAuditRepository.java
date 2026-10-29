package com.example.memoryassistant.repository;

import com.example.memoryassistant.entity.MemoryReviewAuditEntity;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MemoryReviewAuditRepository extends JpaRepository<MemoryReviewAuditEntity, String> {
    List<MemoryReviewAuditEntity> findByReviewIdOrderByCreatedAtDesc(String reviewId, Pageable page);
    void deleteByUserId(String userId);
    void deleteByReviewId(String reviewId);
    boolean existsByReviewIdAndActorIdAndAction(String reviewId, String actorId, String action);
}
