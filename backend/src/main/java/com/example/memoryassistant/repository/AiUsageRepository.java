package com.example.memoryassistant.repository;

import com.example.memoryassistant.entity.AiUsageEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AiUsageRepository extends JpaRepository<AiUsageEntity, String> {
    void deleteByUserId(String userId);
}
