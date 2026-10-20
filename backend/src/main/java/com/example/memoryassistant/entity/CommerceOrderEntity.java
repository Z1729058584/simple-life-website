package com.example.memoryassistant.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter @Setter @Entity @Table(name = "commerce_orders")
public class CommerceOrderEntity {
    @Id @Column(length = 36)
    private String id;
    @Column(nullable = false, length = 36)
    private String userId;
    @Column(nullable = false, length = 32)
    private String productId;
    @Column(nullable = false)
    private int amountCents;
    @Column(nullable = false, length = 16)
    private String status;
    @Column(length = 64)
    private String alipayTradeNo;
    @Column(nullable = false)
    private LocalDateTime createdAt;
    private LocalDateTime paidAt;
    @Version
    private Long version;
}
