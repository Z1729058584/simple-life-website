package com.example.memoryassistant.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.Setter;

@Getter @Setter @Entity @Table(name = "ai_provider_daily_budgets")
public class AiProviderBudgetEntity {
    @Id @Column(length = 10)
    private String day;
    @Column(nullable = false)
    private int attempts;
    private Long flashPromptTokens;
    private Long flashCachedTokens;
    private Long flashCompletionTokens;
    private Long proPromptTokens;
    private Long proCachedTokens;
    private Long proCompletionTokens;
    private Long successfulSearches;
    @Version private Long version;
}
