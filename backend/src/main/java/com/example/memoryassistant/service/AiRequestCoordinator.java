package com.example.memoryassistant.service;

import com.example.memoryassistant.model.ChatResponse;
import com.example.memoryassistant.config.AppProperties;
import com.example.memoryassistant.repository.AiUsageRepository;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class AiRequestCoordinator {
    private final AiCreditService credits;
    private final AiUsageRepository usages;
    private final Object[] locks = new Object[256];
    private final Set<String> active = ConcurrentHashMap.newKeySet();
    private final Map<String, Integer> activeCounts = new ConcurrentHashMap<>();
    private final Map<String, ArrayDeque<Instant>> rateWindows = new ConcurrentHashMap<>();
    private final AppProperties properties;
    private final int reservationTimeoutMinutes;

    public AiRequestCoordinator(AiCreditService credits, AiUsageRepository usages, AppProperties properties,
        @Value("${app.ai.reservation-timeout-minutes:15}") int timeoutMinutes) {
        this.credits = credits;
        this.usages = usages;
        this.properties = properties;
        this.reservationTimeoutMinutes = Math.max(10, Math.min(60, timeoutMinutes));
        java.util.Arrays.setAll(locks, ignored -> new Object());
    }

    public ChatResponse execute(String owner, String requestId, Supplier<ChatResponse> operation) {
        String id = owner + ":" + requestId;
        synchronized (lock(owner)) {
            if (active.contains(id)) throw new IllegalArgumentException("该 AI 请求正在处理，请稍后重试");
            ChatResponse replay = credits.replay(owner, requestId);
            if (replay != null) return replay;
            Instant now = Instant.now();
            ArrayDeque<Instant> window = rateWindows.computeIfAbsent(owner, ignored -> new ArrayDeque<>());
            prune(window, now);
            if (activeCounts.getOrDefault(owner, 0) >= Math.max(1, Math.min(4, properties.getAiAccountMaxConcurrent()))) {
                throw new AiCapacityException("此账号已有 AI 请求处理中，请稍后再试；本次不扣次数");
            }
            if (window.size() >= Math.max(1, Math.min(60, properties.getAiAccountRequestsPerMinute()))) {
                throw new AiCapacityException("此账号 AI 请求过于频繁，请一分钟后再试；本次不扣次数");
            }
            var reservation = credits.reserve(owner, requestId);
            if (!reservation.fresh()) return reservation.replay();
            active.add(id);
            activeCounts.merge(owner, 1, Integer::sum);
            window.addLast(now);
        }
        try {
            ChatResponse response = operation.get();
            synchronized (lock(owner)) { credits.finish(owner, requestId, response); }
            return response;
        } catch (RuntimeException ex) {
            synchronized (lock(owner)) { credits.fail(owner, requestId); }
            throw ex;
        } finally {
            synchronized (lock(owner)) {
                active.remove(id);
                activeCounts.computeIfPresent(owner, (ignored, count) -> count <= 1 ? null : count - 1);
            }
        }
    }

    // At most 100 abandoned reservations per pass; live operations are never reclaimed.
    @Scheduled(initialDelay = 60000, fixedDelay = 60000)
    public void reclaimAbandoned() { reclaimExpired(); }

    public int reclaimExpired() {
        for (var entry : rateWindows.entrySet()) {
            synchronized (lock(entry.getKey())) {
                prune(entry.getValue(), Instant.now());
                if (entry.getValue().isEmpty() && !activeCounts.containsKey(entry.getKey())) {
                    rateWindows.remove(entry.getKey(), entry.getValue());
                }
            }
        }
        LocalDateTime cutoff = LocalDateTime.now(ZoneOffset.UTC).minusMinutes(reservationTimeoutMinutes);
        int reclaimed = 0;
        for (var usage : usages.findTop100ByStatusAndCreatedAtBeforeOrderByCreatedAtAsc("RESERVED", cutoff)) {
            synchronized (lock(usage.getUserId())) {
                if (active.contains(usage.getId())) continue;
                try {
                    if (credits.expire(usage.getId(), cutoff)) reclaimed++;
                } catch (org.springframework.dao.DataAccessException ignored) {
                    // An optimistic conflict rolls back the refund; a later bounded pass retries it.
                }
            }
        }
        return reclaimed;
    }

    private Object lock(String owner) { return locks[Math.floorMod(owner.hashCode(), locks.length)]; }
    private void prune(ArrayDeque<Instant> window, Instant now) {
        while (!window.isEmpty() && !window.peekFirst().isAfter(now.minusSeconds(60))) window.removeFirst();
    }
}
