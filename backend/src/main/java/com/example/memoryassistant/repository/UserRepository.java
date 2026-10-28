package com.example.memoryassistant.repository;

import com.example.memoryassistant.entity.UserEntity;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<UserEntity, String> {
    interface RegistrationRow { String getEmail(); java.time.LocalDateTime getCreatedAt(); }
    interface RegistrationDay { java.time.LocalDateTime getCreatedAt(); }
    @org.springframework.data.jpa.repository.Query("select u.email as email, u.createdAt as createdAt from UserEntity u")
    org.springframework.data.domain.Page<RegistrationRow> registrations(org.springframework.data.domain.Pageable pageable);
    @org.springframework.data.jpa.repository.Query("select u.createdAt as createdAt from UserEntity u where u.createdAt >= :start and u.createdAt < :end")
    java.util.List<RegistrationDay> registrationDates(
        @org.springframework.data.repository.query.Param("start") java.time.LocalDateTime start,
        @org.springframework.data.repository.query.Param("end") java.time.LocalDateTime end);
    Optional<UserEntity> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
}
