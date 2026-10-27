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
    // Kept only for payment reconciliation after the account is deleted.
    @Column(length = 320)
    private String buyerEmail;
    @Column(nullable = false, length = 32)
    private String productId;
    @Column(nullable = false)
    private int amountCents;
    @Column(nullable = false, length = 16)
    private String status;
    @Column(length = 64)
    private String alipayTradeNo;
    @Column(length = 128)
    private String refundReference;
    @Column(nullable = false)
    private LocalDateTime createdAt;
    private LocalDateTime paidAt;
    private LocalDateTime refundedAt;
    @Version
    private Long version;
}
