package com.example.memoryassistant.service;

import com.example.memoryassistant.config.AppProperties;
import com.example.memoryassistant.entity.AiProviderBudgetEntity;
import com.example.memoryassistant.repository.AiProviderBudgetRepository;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class ProviderAttemptBudget {
    private final AiProviderBudgetRepository budgets;
    private final TransactionTemplate transaction;
    private final AppProperties properties;

    public ProviderAttemptBudget(AiProviderBudgetRepository budgets, PlatformTransactionManager manager, AppProperties properties) {
        this.budgets = budgets;
        this.transaction = new TransactionTemplate(manager);
        this.transaction.setPropagationBehavior(org.springframework.transaction.TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.properties = properties;
    }

    // Commit before sending the provider request. Failed attempts and process restarts never refund this counter.
    public synchronized void acquire() {
        transaction.executeWithoutResult(ignored -> {
            String day = LocalDate.now(ZoneId.of("Asia/Shanghai")).toString();
            AiProviderBudgetEntity budget = budgets.findById(day).orElseGet(() -> {
                var created = new AiProviderBudgetEntity(); created.setDay(day); return created;
            });
            if (budget.getAttempts() >= Math.max(0, properties.getAiDailyProviderAttempts())) {
                var now = java.time.ZonedDateTime.now(ZoneId.of("Asia/Shanghai"));
                long retry = java.time.Duration.between(now, now.toLocalDate().plusDays(1).atStartOfDay(now.getZone())).toSeconds() + 1;
                throw new AiCapacityException("平台 AI 今日调用预算已用完，请明天再试；本次不扣次数", retry);
            }
            budget.setAttempts(Math.addExact(budget.getAttempts(), 1));
            budgets.saveAndFlush(budget);
        });
    }

    public boolean hasCapacity() {
        int limit = Math.max(0, properties.getAiDailyProviderAttempts());
        if (limit == 0) return false;
        return budgets.findById(LocalDate.now(ZoneId.of("Asia/Shanghai")).toString())
            .map(budget -> budget.getAttempts() < limit).orElse(true);
    }
}
