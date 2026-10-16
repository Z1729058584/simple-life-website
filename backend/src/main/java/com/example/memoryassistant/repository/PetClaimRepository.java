package com.example.memoryassistant.repository;

import com.example.memoryassistant.entity.PetClaimEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PetClaimRepository extends JpaRepository<PetClaimEntity, String> {}
