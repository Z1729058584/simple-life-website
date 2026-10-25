package com.example.memoryassistant.service;

import com.example.memoryassistant.entity.AiCreditWalletEntity;
import com.example.memoryassistant.entity.AiUsageEntity;
import com.example.memoryassistant.model.ChatResponse;
import com.example.memoryassistant.repository.AiCreditWalletRepository;
import com.example.memoryassistant.repository.AiUsageRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AiCreditServiceTest {
    private final AiCreditWalletRepository wallets = mock(AiCreditWalletRepository.class);
    private final AiUsageRepository usages = mock(AiUsageRepository.class);
    private final Map<String, AiCreditWalletEntity> walletRows = new HashMap<>();
    private final Map<String, AiUsageEntity> usageRows = new HashMap<>();
    private final AiCreditService credits;

    AiCreditServiceTest() {
        when(wallets.findById(any())).thenAnswer(call -> Optional.ofNullable(walletRows.get(call.getArgument(0))));
        when(wallets.saveAndFlush(any())).thenAnswer(call -> {
            AiCreditWalletEntity row = call.getArgument(0); walletRows.put(row.getUserId(), row); return row;
        });
        when(usages.findById(any())).thenAnswer(call -> Optional.ofNullable(usageRows.get(call.getArgument(0))));
        when(usages.saveAndFlush(any())).thenAnswer(call -> {
            AiUsageEntity row = call.getArgument(0); usageRows.put(row.getId(), row); return row;
        });
        when(usages.settle(anyString(), anyString(), nullable(String.class))).thenAnswer(call -> {
            AiUsageEntity row = usageRows.get(call.getArgument(0));
            if (row == null || !"RESERVED".equals(row.getStatus())) return 0;
            row.setStatus(call.getArgument(1)); row.setResponseJson(call.getArgument(2)); return 1;
        });
        credits = new AiCreditService(wallets, usages, new ObjectMapper());
    }

    @Test void twentyFreeCallsThenPaymentRequiredAndFallbackRefunds() {
        String last = null;
        for (int i = 0; i < 20; i++) {
            last = UUID.randomUUID().toString();
            credits.reserve("owner", last);
        }
        String next = UUID.randomUUID().toString();
        assertEquals(20, walletRows.get("owner").getFreeUsed());
        assertThrows(AiQuotaExceededException.class, () -> credits.reserve("owner", next));
        ChatResponse fallback = new ChatResponse("基础回复", List.of(), List.of(), "fallback", "deepseek", null, "network error");
        credits.finish("owner", last, fallback);
        assertEquals(19, walletRows.get("owner").getFreeUsed());
        assertEquals(fallback, credits.reserve("owner", last).replay());
        credits.reserve("owner", next);
        assertEquals(20, walletRows.get("owner").getFreeUsed());
    }

    @Test void purchasedCreditsAreDebitedAndFailedCallRefunded() {
        AiCreditWalletEntity wallet = CommerceService.newWallet("owner");
        wallet.setFreeUsed(CommerceService.MONTHLY_FREE); wallet.setPaidCredits(100); walletRows.put("owner", wallet);
        String request = UUID.randomUUID().toString();
        credits.reserve("owner", request);
        assertEquals(99, wallet.getPaidCredits());
        credits.fail("owner", request);
        assertEquals(100, wallet.getPaidCredits());
        assertThrows(IllegalArgumentException.class, () -> credits.reserve("owner", request));
    }

    @Test void successfulAiReplyConsumesExactlyOneFreeCall() {
        String request = UUID.randomUUID().toString();
        credits.reserve("owner", request);
        ChatResponse reply = new ChatResponse("你好", List.of(), List.of(), "ai", "deepseek", "deepseek-flash", null);
        credits.finish("owner", request, reply);
        assertEquals(1, walletRows.get("owner").getFreeUsed());
        assertEquals(reply, credits.reserve("owner", request).replay());
        assertEquals(1, walletRows.get("owner").getFreeUsed());
    }

    @Test void newBeijingMonthResetsFreeCallsWithoutRemovingPaidCredits() {
        AiCreditWalletEntity wallet = CommerceService.newWallet("owner");
        wallet.setFreeMonth("2000-01"); wallet.setFreeUsed(2); wallet.setPaidCredits(100);
        walletRows.put("owner", wallet);
        credits.reserve("owner", UUID.randomUUID().toString());
        assertEquals(1, wallet.getFreeUsed());
        assertEquals(100, wallet.getPaidCredits());
        assertThrows(IllegalArgumentException.class, () -> credits.reserve("owner", "-".repeat(36)));
    }
}
