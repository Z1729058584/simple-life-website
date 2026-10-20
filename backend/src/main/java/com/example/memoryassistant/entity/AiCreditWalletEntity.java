package com.example.memoryassistant.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.Setter;

@Getter @Setter @Entity @Table(name = "ai_credit_wallets")
public class AiCreditWalletEntity {
    @Id @Column(length = 36)
    private String userId;
    @Column(nullable = false, length = 7)
    private String freeMonth;
    @Column(nullable = false)
    private int freeUsed;
    @Column(nullable = false)
    private int paidCredits;
    @Version
    private Long version;
}
