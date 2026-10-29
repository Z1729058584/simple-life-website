package com.example.memoryassistant.service;

import com.example.memoryassistant.entity.CommerceOrderEntity;
import com.example.memoryassistant.entity.UserEntity;
import com.example.memoryassistant.repository.AiCreditWalletRepository;
import com.example.memoryassistant.repository.AiUsageRepository;
import com.example.memoryassistant.repository.CommerceOrderRepository;
import com.example.memoryassistant.repository.ConversationTurnRepository;
import com.example.memoryassistant.repository.GameSaveRepository;
import com.example.memoryassistant.repository.MemoryRepository;
import com.example.memoryassistant.repository.PetClaimRepository;
import com.example.memoryassistant.repository.PetDeviceRepository;
import com.example.memoryassistant.repository.PetHomeRepository;
import com.example.memoryassistant.repository.SkinEntitlementRepository;
import com.example.memoryassistant.repository.UserRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AccountServiceTest {
    @Test void deletingAccountPreservesOrdersWithBuyerEmailForReconciliation() {
        var users = mock(UserRepository.class);
        var orders = mock(CommerceOrderRepository.class);
        var user = new UserEntity();
        user.setId("owner");
        user.setEmail("buyer@example.com");
        var paid = new CommerceOrderEntity();
        paid.setUserId("owner");
        paid.setStatus("PAID");
        var pending = new CommerceOrderEntity();
        pending.setUserId("owner");
        pending.setStatus("PENDING");
        when(users.findById("owner")).thenReturn(Optional.of(user));
        when(orders.findByUserId("owner")).thenReturn(List.of(paid, pending));

        var service = new AccountService(users, mock(MemoryRepository.class),
            mock(ConversationTurnRepository.class), mock(PetHomeRepository.class),
            mock(PetDeviceRepository.class), mock(PetClaimRepository.class),
            mock(GameSaveRepository.class), orders, mock(SkinEntitlementRepository.class),
            mock(AiCreditWalletRepository.class), mock(AiUsageRepository.class),
            mock(com.example.memoryassistant.repository.MemoryReviewRepository.class),
            mock(com.example.memoryassistant.repository.MemoryReviewAuditRepository.class));
        service.deleteAccount("owner");

        assertEquals("buyer@example.com", paid.getBuyerEmail());
        assertEquals("buyer@example.com", pending.getBuyerEmail());
        verify(orders).saveAll(List.of(paid, pending));
        verify(users).deleteById("owner");
    }
}
