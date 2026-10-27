package com.example.memoryassistant.service;

import com.example.memoryassistant.config.AppProperties;
import com.example.memoryassistant.entity.AiProviderBudgetEntity;
import com.example.memoryassistant.repository.AiProviderBudgetRepository;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import java.time.ZoneId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class ProviderAttemptBudget {
    private static final Logger log = LoggerFactory.getLogger(ProviderAttemptBudget.class);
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
    public synchronized String acquire() {
        return transaction.execute(ignored -> {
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
            return day;
        });
    }

    public synchronized void recordChatUsage(String day, String model, JsonNode usage) {
        if (day == null || usage == null || !usage.isObject()) return;
        long prompt = nonnegative(usage.path("prompt_tokens"));
        long cached = nonnegative(usage.path("prompt_cache_hit_tokens"));
        if (cached == 0) cached = nonnegative(usage.path("prompt_tokens_details").path("cached_tokens"));
        cached = Math.min(prompt, cached);
        long completion = nonnegative(usage.path("completion_tokens"));
        try {
            long cacheHits = cached;
            transaction.executeWithoutResult(ignored -> {
                var budget = budgets.findById(day).orElseThrow();
                if ("deepseek-v4-pro".equals(model)) {
                    budget.setProPromptTokens(add(budget.getProPromptTokens(), prompt));
                    budget.setProCachedTokens(add(budget.getProCachedTokens(), cacheHits));
                    budget.setProCompletionTokens(add(budget.getProCompletionTokens(), completion));
                } else {
                    budget.setFlashPromptTokens(add(budget.getFlashPromptTokens(), prompt));
                    budget.setFlashCachedTokens(add(budget.getFlashCachedTokens(), cacheHits));
                    budget.setFlashCompletionTokens(add(budget.getFlashCompletionTokens(), completion));
                }
                budgets.saveAndFlush(budget);
            });
        } catch (RuntimeException ex) {
            log.warn("Could not record provider token usage for {}", day, ex);
        }
    }

    public synchronized void recordSearchSuccess(String day) {
        if (day == null) return;
        try {
            transaction.executeWithoutResult(ignored -> {
                var budget = budgets.findById(day).orElseThrow();
                budget.setSuccessfulSearches(add(budget.getSuccessfulSearches(), 1));
                budgets.saveAndFlush(budget);
            });
        } catch (RuntimeException ex) {
            log.warn("Could not record provider search usage for {}", day, ex);
        }
    }

    private static long nonnegative(JsonNode value) { return value.canConvertToLong() ? Math.max(0, value.asLong()) : 0; }
    private static long add(Long current, long value) { return Math.addExact(current == null ? 0 : current, value); }

    public boolean hasCapacity() {
        int limit = Math.max(0, properties.getAiDailyProviderAttempts());
        if (limit == 0) return false;
        return budgets.findById(LocalDate.now(ZoneId.of("Asia/Shanghai")).toString())
            .map(budget -> budget.getAttempts() < limit).orElse(true);
    }
}
