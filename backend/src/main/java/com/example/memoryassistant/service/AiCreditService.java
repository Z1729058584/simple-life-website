package com.example.memoryassistant.service;

import com.example.memoryassistant.entity.AiCreditWalletEntity;
import com.example.memoryassistant.entity.AiUsageEntity;
import com.example.memoryassistant.model.ChatResponse;
import com.example.memoryassistant.repository.AiCreditWalletRepository;
import com.example.memoryassistant.repository.AiUsageRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.YearMonth;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AiCreditService {
    private final AiCreditWalletRepository wallets;
    private final AiUsageRepository usages;
    private final ObjectMapper json;

    public AiCreditService(AiCreditWalletRepository wallets, AiUsageRepository usages, ObjectMapper json) {
        this.wallets = wallets;
        this.usages = usages;
        this.json = json;
    }

    public record Reservation(boolean fresh, ChatResponse replay) {}

    @Transactional(readOnly = true)
    public ChatResponse replay(String userId, String requestId) {
        AiUsageEntity prior = usages.findById(userId + ":" + canonicalRequestId(requestId)).orElse(null);
        if (prior == null) return null;
        if (prior.getResponseJson() == null) throw new IllegalArgumentException("该 AI 请求正在处理或已失败，请换一个请求编号");
        try { return json.readValue(prior.getResponseJson(), ChatResponse.class); }
        catch (JsonProcessingException ex) { throw new IllegalStateException("已处理的 AI 请求无法读取", ex); }
    }

    @Transactional
    public Reservation reserve(String userId, String requestId) {
        String canonicalRequestId = canonicalRequestId(requestId);
        String id = userId + ":" + canonicalRequestId;
        AiUsageEntity prior = usages.findById(id).orElse(null);
        if (prior != null) {
            if (prior.getResponseJson() != null) {
                try { return new Reservation(false, json.readValue(prior.getResponseJson(), ChatResponse.class)); }
                catch (JsonProcessingException ex) { throw new IllegalStateException("已处理的 AI 请求无法读取", ex); }
            }
            throw new IllegalArgumentException("该 AI 请求正在处理或已失败，请换一个请求编号");
        }
        String month = YearMonth.now(ZoneId.of("Asia/Shanghai")).toString();
        AiCreditWalletEntity wallet = wallets.findById(userId).orElseGet(() -> CommerceService.newWallet(userId));
        if (!month.equals(wallet.getFreeMonth())) {
            wallet.setFreeMonth(month);
            wallet.setFreeUsed(0);
        }
        boolean free = wallet.getFreeUsed() < CommerceService.MONTHLY_FREE;
        if (free) wallet.setFreeUsed(wallet.getFreeUsed() + 1);
        else if (wallet.getPaidCredits() > 0) wallet.setPaidCredits(wallet.getPaidCredits() - 1);
        else throw new AiQuotaExceededException();
        wallets.saveAndFlush(wallet);

        AiUsageEntity usage = new AiUsageEntity();
        usage.setId(id);
        usage.setUserId(userId);
        usage.setRequestId(canonicalRequestId);
        usage.setFreeMonth(month);
        usage.setFreeCredit(free);
        usage.setStatus("RESERVED");
        usage.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));
        usages.saveAndFlush(usage);
        return new Reservation(true, null);
    }

    public static String canonicalRequestId(String requestId) {
        if (requestId != null) {
            try {
                String canonical = UUID.fromString(requestId).toString();
                if (canonical.equalsIgnoreCase(requestId)) return canonical;
            } catch (IllegalArgumentException ignored) {
                // Report the same validation error for malformed and noncanonical UUIDs.
            }
        }
        throw new IllegalArgumentException("请提供 UUID 格式的 Idempotency-Key");
    }

    @Transactional
    public void finish(String userId, String requestId, ChatResponse response) {
        AiUsageEntity usage = usages.findById(userId + ":" + requestId.toLowerCase(java.util.Locale.ROOT))
            .orElseThrow(() -> new IllegalStateException("AI 预留记录不存在"));
        if (!"RESERVED".equals(usage.getStatus())) throw new IllegalStateException("AI 请求已经结算");
        String responseJson;
        try { responseJson = json.writeValueAsString(response); }
        catch (JsonProcessingException ex) { throw new IllegalStateException("AI 响应无法保存", ex); }
        boolean succeeded = "ai".equals(response.mode());
        if (usages.settle(usage.getId(), succeeded ? "SUCCEEDED" : "REFUNDED", responseJson) != 1) {
            throw new IllegalStateException("AI 请求已经结算");
        }
        if (!succeeded) refund(usage);
    }

    @Transactional
    public void fail(String userId, String requestId) {
        AiUsageEntity usage = usages.findById(userId + ":" + requestId.toLowerCase(java.util.Locale.ROOT)).orElse(null);
        if (usage == null || !"RESERVED".equals(usage.getStatus())) return;
        if (usages.settle(usage.getId(), "FAILED", null) == 1) refund(usage);
    }

    @Transactional
    public boolean expire(String usageId, LocalDateTime cutoff) {
        AiUsageEntity usage = usages.findById(usageId).orElse(null);
        if (usage == null || !"RESERVED".equals(usage.getStatus()) || !usage.getCreatedAt().isBefore(cutoff)) return false;
        if (usages.expire(usageId, cutoff) != 1) return false;
        refund(usage);
        return true;
    }

    private void refund(AiUsageEntity usage) {
        AiCreditWalletEntity wallet = wallets.findById(usage.getUserId())
            .orElseThrow(() -> new IllegalStateException("AI 钱包不存在"));
        if (usage.isFreeCredit()) {
            if (usage.getFreeMonth().equals(wallet.getFreeMonth())) wallet.setFreeUsed(Math.max(0, wallet.getFreeUsed() - 1));
        } else wallet.setPaidCredits(Math.addExact(wallet.getPaidCredits(), 1));
        wallets.saveAndFlush(wallet);
    }
}
