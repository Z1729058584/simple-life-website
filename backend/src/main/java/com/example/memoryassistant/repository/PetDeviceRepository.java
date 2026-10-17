package com.example.memoryassistant.repository;

import com.example.memoryassistant.entity.PetDeviceEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PetDeviceRepository extends JpaRepository<PetDeviceEntity, String> {
    Optional<PetDeviceEntity> findByPairingHash(String pairingHash);
    Optional<PetDeviceEntity> findByTokenHash(String tokenHash);
    List<PetDeviceEntity> findByUserIdAndPairedAtIsNotNullAndRevokedAtIsNullOrderByPairedAtDesc(String userId);
    void deleteByUserId(String userId);
}
