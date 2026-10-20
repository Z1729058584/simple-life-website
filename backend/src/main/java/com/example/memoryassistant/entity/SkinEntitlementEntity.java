package com.example.memoryassistant.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter @Setter @Entity @Table(name = "skin_entitlements")
public class SkinEntitlementEntity {
    @Id @Column(length = 36)
    private String userId;
    @Column(nullable = false, length = 36)
    private String orderId;
    @Column(nullable = false)
    private LocalDateTime grantedAt;
}
