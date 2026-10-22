package com.example.memoryassistant.repository;

import com.example.memoryassistant.entity.AiUsageEntity;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AiUsageRepository extends JpaRepository<AiUsageEntity, String> {
    void deleteByUserId(String userId);
    List<AiUsageEntity> findTop100ByStatusAndCreatedAtBeforeOrderByCreatedAtAsc(String status, LocalDateTime cutoff);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update AiUsageEntity u set u.status = :status, u.responseJson = :response where u.id = :id and u.status = 'RESERVED'")
    int settle(@Param("id") String id, @Param("status") String status, @Param("response") String response);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update AiUsageEntity u set u.status = 'EXPIRED' where u.id = :id and u.status = 'RESERVED' and u.createdAt < :cutoff")
    int expire(@Param("id") String id, @Param("cutoff") LocalDateTime cutoff);
}
