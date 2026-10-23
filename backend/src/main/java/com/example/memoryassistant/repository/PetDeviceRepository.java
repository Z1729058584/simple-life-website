package com.example.memoryassistant.repository;

import com.example.memoryassistant.entity.PetDeviceEntity;
import java.util.List;
import java.util.Optional;
import java.time.LocalDateTime;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PetDeviceRepository extends JpaRepository<PetDeviceEntity, String> {
    Optional<PetDeviceEntity> findByPairingHash(String pairingHash);
    Optional<PetDeviceEntity> findByTokenHash(String tokenHash);
    List<PetDeviceEntity> findByUserIdAndPairedAtIsNotNullAndRevokedAtIsNullOrderByPairedAtDesc(String userId);
    void deleteByUserId(String userId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update PetDeviceEntity d set d.scopes = :scopes, d.version = d.version + 1 where d.id = :id and d.version = :version and d.revokedAt is null and d.pairedAt is not null")
    int authorizeAi(@Param("id") String id, @Param("version") Long version, @Param("scopes") String scopes);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update PetDeviceEntity d set d.revokedAt = :now, d.version = d.version + 1 where d.id = :id and d.userId = :owner")
    int revokeOwned(@Param("owner") String owner, @Param("id") String id, @Param("now") LocalDateTime now);
}
