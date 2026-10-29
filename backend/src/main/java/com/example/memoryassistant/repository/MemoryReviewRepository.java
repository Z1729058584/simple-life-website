package com.example.memoryassistant.repository;

import com.example.memoryassistant.entity.MemoryReviewEntity;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MemoryReviewRepository extends JpaRepository<MemoryReviewEntity, String> {
    List<MemoryReviewEntity> findByUserId(String userId);
    Page<MemoryReviewEntity> findByUserId(String userId, Pageable page);
    Page<MemoryReviewEntity> findByStatus(MemoryReviewEntity.Status status, Pageable page);
    long countByUserIdAndSubmittedAtAfter(String userId, Instant after);
    List<MemoryReviewEntity> findBySubmittedAtBeforeAndSnapshotIsNotNull(Instant before, Pageable page);
    List<MemoryReviewEntity> findBySubmittedAtBefore(Instant before, Pageable page);
    void deleteByUserId(String userId);
}
