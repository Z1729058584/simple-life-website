package com.example.memoryassistant.repository;

import com.example.memoryassistant.entity.GameSaveEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GameSaveRepository extends JpaRepository<GameSaveEntity, String> {}
