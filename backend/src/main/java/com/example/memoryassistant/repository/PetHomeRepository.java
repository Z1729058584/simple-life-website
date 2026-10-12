package com.example.memoryassistant.repository;

import com.example.memoryassistant.entity.PetHomeEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface PetHomeRepository extends JpaRepository<PetHomeEntity, String> {
    Optional<PetHomeEntity> findByPublicId(String publicId);
}
