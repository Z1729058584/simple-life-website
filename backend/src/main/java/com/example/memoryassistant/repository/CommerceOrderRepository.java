package com.example.memoryassistant.repository;

import com.example.memoryassistant.entity.CommerceOrderEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CommerceOrderRepository extends JpaRepository<CommerceOrderEntity, String> {
    List<CommerceOrderEntity> findTop10ByUserIdOrderByCreatedAtDesc(String userId);
    List<CommerceOrderEntity> findByUserId(String userId);
}
